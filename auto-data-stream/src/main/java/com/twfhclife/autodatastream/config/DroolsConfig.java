package com.twfhclife.autodatastream.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.kie.api.KieServices;
import org.kie.api.builder.KieBuilder;
import org.kie.api.builder.KieFileSystem;
import org.kie.api.builder.Message;
import org.kie.api.runtime.KieContainer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class DroolsConfig {

    public static final String BIZ_MISF_LOGIN = "MISF_LOGIN";
    public static final String BIZ_MISF_FORCE_LOGIN = "MISF_FORCE-LOGIN";
    public static final String BIZ_MISF_OPERATION = "MISF_OPERATION";
    public static final String BIZ_ESERVICE_JD_LOGIN = "ESERVICE_JD_LOGIN";
    public static final String BIZ_ESERVICE_JD_FORCE_LOGIN = "ESERVICE_JD_FORCE-LOGIN";
    public static final String BIZ_ESERVICE_JD_OPERATION = "ESERVICE_JD_OPERATION";
    public static final String LOG_RULES_KSESSION = "logRulesKSession";

    private static final String KMODULE_RESOURCE = "META-INF/kmodule.xml";
    private static final String KFS_KMODULE = "src/main/resources/" + KMODULE_RESOURCE;
    private static final String KFS_ROOT = "src/main/resources/";
    private static final String CLASS_PATH_DRL_PATTERN =
            "classpath*:com/twfhclife/autodatastream/logrules/**/*.drl";
    private static final String DRL_SUFFIX = ".drl";

    private final Environment environment;

    @Bean
    public KieContainer kieContainer() {
        KieServices kieServices = KieServices.Factory.get();
        Optional<ExternalRules> external = findExternalRules(environment);
        if (external.isEmpty()) {
            return kieServices.getKieClasspathContainer();
        }
        return buildExternalContainer(kieServices, external.get());
    }

    private Optional<ExternalRules> findExternalRules(Environment environment) {
        List<Path> configDirectories = resolveConfigDirectories(environment);
        if (configDirectories.isEmpty()) {
            log.info("未設定 spring.config.location / spring.config.additional-location，使用 classpath 內建 Drools 規則");
            return Optional.empty();
        }
        for (Path dir : configDirectories) {
            Path resourcesDir = dir.resolve("resources");
            Path mavenResourcesDir = dir.resolve("src/main/resources");
            Optional<ExternalRules> rules = findKmodule(dir, dir)
                    .or(() -> findKmodule(resourcesDir, resourcesDir))
                    .or(() -> findKmodule(mavenResourcesDir, mavenResourcesDir));
            if (rules.isPresent()) {
                return rules;
            }
        }
        log.warn("在指定的規則目錄中找不到外部 kmodule.xml（{}），改用 classpath 內建 Drools 規則",
                configDirectories);
        return Optional.empty();
    }

    private Optional<ExternalRules> findKmodule(Path baseDir, Path resourceRoot) {
        Path metaInfKmodule = baseDir.resolve(KMODULE_RESOURCE);
        if (Files.isRegularFile(metaInfKmodule)) {
            return Optional.of(new ExternalRules(resourceRoot, metaInfKmodule));
        }
        Path rootKmodule = baseDir.resolve("kmodule.xml");
        if (Files.isRegularFile(rootKmodule)) {
            return Optional.of(new ExternalRules(resourceRoot, rootKmodule));
        }
        return Optional.empty();
    }

    private List<Path> resolveConfigDirectories(Environment environment) {
        List<Path> directories = new ArrayList<>();
        addConfigLocations(directories, environment.getProperty("app.drools.rules-location"));
        addConfigLocations(directories, environment.getProperty("spring.config.location"));
        addConfigLocations(directories, environment.getProperty("spring.config.additional-location"));
        return directories;
    }

    private void addConfigLocations(List<Path> directories, String rawLocations) {
        if (StringUtils.isBlank(rawLocations)) {
            return;
        }
        String[] locations = rawLocations.split(",");
        for (int i = locations.length - 1; i >= 0; i--) {
            Path directory = toDirectory(locations[i]);
            if (directory != null && !directories.contains(directory)) {
                directories.add(directory);
            }
        }
    }

    private Path toDirectory(String rawLocation) {
        String location = rawLocation.trim();
        if (StringUtils.isEmpty(location) || location.startsWith("classpath:")) {
            return null;
        }
        if (location.startsWith("optional:")) {
            location = location.substring("optional:".length());
        }

        Path path;
        try {
            if (location.startsWith("file:")) {
                String pathPart = location.substring("file:".length());
                path = pathPart.startsWith("//")
                        ? Paths.get(URI.create("file:" + pathPart))
                        : Paths.get(pathPart);
            } else if (location.contains("://")) {
                return null;
            } else {
                path = Paths.get(location);
            }
        } catch (RuntimeException e) {
            log.warn("忽略無法解析的 spring.config.location 項目：{}", rawLocation, e);
            return null;
        }

        if (Files.isRegularFile(path)) {
            path = path.getParent();
        }
        if (path == null || !Files.isDirectory(path)) {
            return null;
        }
        return path.toAbsolutePath().normalize();
    }

    private KieContainer buildExternalContainer(KieServices kieServices, ExternalRules rules) {
        log.info("載入外部 Drools 規則：{}（資源根目錄：{}）", rules.kmodule(), rules.resourceRoot());

        KieFileSystem kieFileSystem = kieServices.newKieFileSystem();
        kieFileSystem.write(KFS_KMODULE,
                kieServices.getResources().newFileSystemResource(rules.kmodule().toFile()));

        List<Path> externalDrls = findDrls(rules.resourceRoot());
        Set<String> externalFileNames = externalDrls.stream()
                .map(path -> path.getFileName().toString())
                .collect(Collectors.toSet());
        for (Path drl : externalDrls) {
            String relativePath = rules.resourceRoot().relativize(drl).toString().replace('\\', '/');
            kieFileSystem.write(KFS_ROOT + relativePath,
                    kieServices.getResources().newFileSystemResource(drl.toFile()));
            log.info("載入外部 DRL：{}", drl);
        }

        int classpathDrlCount = addClasspathDrls(kieServices, kieFileSystem, externalFileNames);
        log.info("外部規則載入完成：{} 個 DRL，另補充 {} 個 classpath DRL", externalDrls.size(), classpathDrlCount);

        KieBuilder kieBuilder = kieServices.newKieBuilder(kieFileSystem);
        kieBuilder.buildAll();
        if (kieBuilder.getResults().hasMessages(Message.Level.ERROR)) {
            throw new IllegalStateException("外部 kmodule.xml 建置失敗：" + rules.kmodule()
                    + "，錯誤：" + kieBuilder.getResults());
        }
        return kieServices.newKieContainer(kieBuilder.getKieModule().getReleaseId());
    }

    private List<Path> findDrls(Path resourceRoot) {
        try (Stream<Path> paths = Files.walk(resourceRoot)) {
            return paths.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(DRL_SUFFIX))
                    .collect(Collectors.toList());
        } catch (IOException e) {
            throw new UncheckedIOException("讀取外部 DRL 失敗：" + resourceRoot, e);
        }
    }

    private int addClasspathDrls(KieServices kieServices, KieFileSystem kieFileSystem,
                                 Set<String> overriddenFileNames) {
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver()
                    .getResources(CLASS_PATH_DRL_PATTERN);
            int added = 0;
            for (Resource resource : resources) {
                String fileName = resource.getFilename();
                if (StringUtils.isBlank(fileName) || overriddenFileNames.contains(fileName)) {
                    continue;
                }
                try (InputStream inputStream = resource.getInputStream()) {
                    byte[] content = inputStream.readAllBytes();
                    String packageName = extractPackageName(content);
                    String folder = StringUtils.isBlank(packageName) ? "classpath-rules" : packageName.replace('.', '/');
                    kieFileSystem.write(KFS_ROOT + folder + "/" + (++added) + "-" + fileName,
                            kieServices.getResources().newByteArrayResource(content));
                }
            }
            return added;
        } catch (IOException e) {
            throw new UncheckedIOException("讀取 classpath DRL 失敗", e);
        }
    }

    private String extractPackageName(byte[] drlContent) {
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("(?m)^\\s*package\\s+([\\w.]+)\\s*;")
                .matcher(new String(drlContent, java.nio.charset.StandardCharsets.UTF_8));
        return matcher.find() ? matcher.group(1) : "";
    }

    @Bean
    public Map<String, String> bizSessionNames() {
        Map<String, String> names = new HashMap<>();
        names.put(BIZ_MISF_LOGIN, LOG_RULES_KSESSION);
        names.put(BIZ_MISF_FORCE_LOGIN, LOG_RULES_KSESSION);
        names.put(BIZ_MISF_OPERATION, LOG_RULES_KSESSION);
        names.put(BIZ_ESERVICE_JD_LOGIN, LOG_RULES_KSESSION);
        names.put(BIZ_ESERVICE_JD_FORCE_LOGIN, LOG_RULES_KSESSION);
        names.put(BIZ_ESERVICE_JD_OPERATION, LOG_RULES_KSESSION);
        return names;
    }

    private record ExternalRules(Path resourceRoot, Path kmodule) {
    }
}
