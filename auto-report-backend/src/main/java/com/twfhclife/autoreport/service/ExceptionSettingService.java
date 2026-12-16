package com.twfhclife.autoreport.service;

import com.twfhclife.autoreport.model.ExceptionSetting;
import com.twfhclife.autoreport.repository.opensearch.ExceptionSettingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ExceptionSettingService {

    private static final String AUTO_CLOSE_ONLY_EVENT_TYPE = "BRUTE_FORCE_LOGIN";

    private final ExceptionSettingRepository repository;

    public List<ExceptionSetting> findAll() throws IOException {
        return repository.findAll();
    }

    public List<ExceptionSetting> findBySystemType(String systemType) throws IOException {
        return repository.findBySystemType(systemType);
    }

    
    public ExceptionSetting save(ExceptionSetting setting) throws IOException {
        LocalDateTime now = LocalDateTime.now();
        String autoProcess = transAutoProcess(setting);
        String autoClose = transAutoClose(setting);
        Optional<ExceptionSetting> existing = repository.findBySystemTypeAndEventType(
                setting.getSystemType(), setting.getEventType());
        if (existing.isPresent()) {
            ExceptionSetting current = existing.get();
            current.setAutoProcess(autoProcess);
            current.setRiskLevel(setting.getRiskLevel());
            current.setAutoClose(autoClose);
            current.setUpdatedAt(now);
            repository.put(current);
            return current;
        }
        setting.setAutoProcess(autoProcess);
        setting.setAutoClose(autoClose);
        setting.setCreatedAt(now);
        setting.setUpdatedAt(now);
        repository.put(setting);
        return setting;
    }

    private static String transAutoProcess(ExceptionSetting setting) {
        if (AUTO_CLOSE_ONLY_EVENT_TYPE.equalsIgnoreCase(setting.getEventType())) {
            return "NONE";
        }
        return setting.getAutoProcess();
    }

    private static String transAutoClose(ExceptionSetting setting) {
        if (AUTO_CLOSE_ONLY_EVENT_TYPE.equalsIgnoreCase(setting.getEventType())) {
            return "Y";
        }
        return setting.getAutoClose();
    }

    
    public void delete(String systemType) throws IOException {
        repository.deleteBySystemType(systemType);
    }

    
    public void delete(String systemType, String eventType) throws IOException {
        repository.deleteBySystemTypeAndEventType(systemType, eventType);
    }
}
