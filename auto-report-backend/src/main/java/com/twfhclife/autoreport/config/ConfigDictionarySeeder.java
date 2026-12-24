package com.twfhclife.autoreport.config;

import com.twfhclife.autoreport.model.ConfigDictionary;
import com.twfhclife.autoreport.repository.opensearch.ConfigDictionaryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;


@Slf4j
@Component
@Order(2)
@RequiredArgsConstructor
public class ConfigDictionarySeeder implements ApplicationRunner {

    /** 只在 uat 環境加入異常通知 Mail 收件者的測試信箱 */
    private static final String UAT_TEST_MAIL = "jansd9450123@gmail.com";

    private static final String MISF_MAIL_TO =
            "barry.lin.hcltech@gmail.com,204437@twfhclife.com.tw,202701@twfhclife.com.tw";
    private static final String ESERVICE_JD_MAIL_TO =
            "203261@twfhclife.com.tw,832244@twfhclife.com.tw,barry.lin.hcltech@gmail.com";

    private final ConfigDictionaryRepository repository;
    private final Environment environment;

    @Override
    public void run(ApplicationArguments args) {
        try {
            if (!repository.indexExists()) {
                log.warn("配置字典索引不存在，略過種子資料寫入：{}", ConfigDictionaryRepository.INDEX);
                return;
            }
            Set<String> existing = new HashSet<>();
            for (ConfigDictionary item : repository.findAll()) {
                existing.add(key(item.getType(), item.getCode()));
            }
            int added = 0;
            for (ConfigDictionary item : defaults()) {
                if (existing.contains(key(item.getType(), item.getCode()))) {
                    continue;
                }
                repository.put(item);
                added++;
            }
            if (added > 0) {
                log.info("配置字典已補寫預設種子資料 {} 筆", added);
            }
        } catch (Exception e) {
            log.warn("配置字典種子資料寫入失敗（服務未啟動？）: {}", e.getMessage());
        }
    }

    private static String key(String type, String code) {
        return type + ":" + code;
    }

    private List<ConfigDictionary> defaults() {
        boolean uat = environment.acceptsProfiles(Profiles.of("uat"));
        List<ConfigDictionary> items = new ArrayList<>(baseDefaults());
        // 異常通知收件者依系統別設定（ExceptionNotifyService 先讀 mailSender_{系統別}，未設定時用共用的 mailSender）
        items.add(item("exceptionNotifyMsg", "mailSender_MISF", withUatTestMail(MISF_MAIL_TO, uat), 7));
        items.add(item("exceptionNotifyMsg", "mailSender_ESERVICE_JD",
                withUatTestMail(ESERVICE_JD_MAIL_TO, uat), 8));
        return items;
    }

    private static String withUatTestMail(String recipients, boolean uat) {
        return uat ? recipients + "," + UAT_TEST_MAIL : recipients;
    }

    private static List<ConfigDictionary> baseDefaults() {
        return List.of(
                item("system_type", "MISF", "行動投保", 1),
                item("system_type", "ESERVICE_JD", "經代系統", 2),
                item("bizName", "MISF_LOGIN", "行動投保登錄", 1),
                item("processStatus", "SUCCESS", "成功", 1),
                item("processStatus", "FAILED", "失敗", 2),
                item("processStatus", "SKIPPED", "未處理", 3),
                item("matchedRule", "TOO_FREQUENT_LOGINS", "頻繁登入", 1),
                item("matchedRule", "TOO_MANY_DAILY_LOGINS", "單日登入次數異常", 2),
                item("matchedRule", "OFF_HOURS_LOGIN", "非上班時間登入", 3),
                item("matchedRule", "TOO_MANY_DAILY_CASE_DETAILS", "大量案件查詢", 4),
                item("matchedRule", "TOO_MANY_DAILY_CASE_WITHDRAWAL", "密集案件撤回", 5),
                item("matchedRule", "TOO_MANY_CASE_WITHDRAWAL", "同案件重複撤回", 6),
                item("matchedRule", "TOO_MANY_DAILY_CASE_QUERY", "同案件密集查詢", 7),
                item("matchedRule", "BRUTE_FORCE_LOGIN", "偵測帳號遭暴力嘗試、異常登入", 8),
                item("matchedRuleDetail", "TOO_FREQUENT_LOGINS", "同一帳號於 ${TOO_FREQUENT_LOGINS_WINDOW_MINUTES} 分鐘內登入達 ${TOO_FREQUENT_LOGINS_COUNT} 次（含）以上。", 1),
                item("matchedRuleDetail", "TOO_MANY_DAILY_LOGINS", "同一帳號單日登入次數達 ${TOO_MANY_DAILY_LOGINS_COUNT} 次（含）以上。", 2),
                item("matchedRuleDetail", "OFF_HOURS_LOGIN", "於非上班時間（平日 ${OFF_HOURS_LOGIN_START_HOUR}:00～${OFF_HOURS_LOGIN_END_HOUR}:00 或非上班日）登入。", 3),
                item("matchedRuleDetail", "TOO_MANY_DAILY_CASE_DETAILS", "單日同一系統別、同一業務名稱、同一帳號案件詳情超過 ${TOO_MANY_DAILY_CASE_DETAILS_COUNT} 筆。", 4),
                item("matchedRuleDetail", "TOO_MANY_DAILY_CASE_WITHDRAWAL", "同一使用者單日案件撤回超過 ${TOO_MANY_DAILY_CASE_WITHDRAWAL_COUNT} 次。", 5),
                item("matchedRuleDetail", "TOO_MANY_CASE_WITHDRAWAL", "同一案件撤回超過 ${TOO_MANY_CASE_WITHDRAWAL_COUNT} 次。", 6),
                item("matchedRuleDetail", "TOO_MANY_DAILY_CASE_QUERY", "同一案件單日查詢超過 ${TOO_MANY_DAILY_CASE_QUERY_COUNT} 次。", 7),
                item("matchedRuleDetail", "BRUTE_FORCE_LOGIN", "因登入失敗造成帳號鎖定(含 OTP 驗證）", 8),
                item("matchedRuleThreshold", "TOO_FREQUENT_LOGINS_COUNT", "5", 1),
                item("matchedRuleThreshold", "TOO_FREQUENT_LOGINS_WINDOW_MINUTES", "10", 2),
                item("matchedRuleThreshold", "TOO_MANY_DAILY_LOGINS_COUNT", "20", 3),
                item("matchedRuleThreshold", "TOO_MANY_DAILY_CASE_DETAILS_COUNT", "50", 4),
                item("matchedRuleThreshold", "TOO_MANY_DAILY_CASE_WITHDRAWAL_COUNT", "5", 5),
                item("matchedRuleThreshold", "TOO_MANY_CASE_WITHDRAWAL_COUNT", "2", 6),
                item("matchedRuleThreshold", "TOO_MANY_DAILY_CASE_QUERY_COUNT", "10", 7),
                item("matchedRuleThreshold", "OFF_HOURS_LOGIN_START_HOUR", "22", 8),
                item("matchedRuleThreshold", "OFF_HOURS_LOGIN_END_HOUR", "06", 9),
                item("riskLevel", "LOW", "低", 1),
                item("riskLevel", "MEDIUM", "中", 2),
                item("riskLevel", "HIGH", "高", 3),
                item("eventStatus", "PENDING", "待處理", 1),
                item("eventStatus", "IN_PROGRESS", "處理中", 2),
                item("eventStatus", "TRACKING", "持續追蹤", 3),
                item("eventStatus", "CLOSED", "已結案", 4),
                item("exceptionNotifyMsg", "smsSender", "0987654321", 1),
                item("exceptionNotifyMsg", "mailSender", "barry.lin.hcltech@gmail.com,204437@twfhclife.com.tw,202701@twfhclife.com.tw", 2),
                item("exceptionNotifyMsg", "mailFrom", "eservice@twfhclife.com.tw", 3),
                item("exceptionNotifyMsg", "mailSubject", "【臺銀人壽異常監控平台】異常事件通知", 4),
                item("exceptionNotifyMsg", "mailTemplate", "<div style='background:#f4f6f9;padding:24px;font-family:Microsoft JhengHei,Arial,sans-serif;color:#333333;'><div style='max-width:680px;margin:0 auto;background:#ffffff;border:1px solid #e3e8ef;border-radius:8px;overflow:hidden;'><div style='background:#1f3a5f;padding:20px 24px;color:#ffffff;'><div style='font-size:13px;opacity:0.85;'>臺銀人壽異常監控平台</div><div style='font-size:20px;font-weight:bold;margin-top:6px;'>異常事件通知</div></div><div style='padding:24px;'><div style='font-size:15px;font-weight:bold;color:#1f3a5f;border-left:4px solid #1f3a5f;padding-left:8px;margin:0 0 12px 0;'>事件資訊</div><table style='width:100%;border-collapse:collapse;font-size:14px;'><tbody><tr><td style='width:110px;padding:8px 12px;background:#f7f9fc;border:1px solid #e3e8ef;color:#5a6b7d;white-space:nowrap;'>事件編號</td><td style='padding:8px 12px;border:1px solid #e3e8ef;'>${eventNo}</td><td style='width:110px;padding:8px 12px;background:#f7f9fc;border:1px solid #e3e8ef;color:#5a6b7d;white-space:nowrap;'>使用者帳號</td><td style='padding:8px 12px;border:1px solid #e3e8ef;'>${account}</td></tr><tr><td style='padding:8px 12px;background:#f7f9fc;border:1px solid #e3e8ef;color:#5a6b7d;white-space:nowrap;'>異常類型</td><td style='padding:8px 12px;border:1px solid #e3e8ef;'>${eventType}</td><td style='padding:8px 12px;background:#f7f9fc;border:1px solid #e3e8ef;color:#5a6b7d;white-space:nowrap;'>使用者姓名</td><td style='padding:8px 12px;border:1px solid #e3e8ef;'>${name}</td></tr><tr><td style='padding:8px 12px;background:#f7f9fc;border:1px solid #e3e8ef;color:#5a6b7d;white-space:nowrap;'>系統平臺</td><td style='padding:8px 12px;border:1px solid #e3e8ef;'>${systemType}</td><td style='padding:8px 12px;background:#f7f9fc;border:1px solid #e3e8ef;color:#5a6b7d;white-space:nowrap;'>通路分支</td><td style='padding:8px 12px;border:1px solid #e3e8ef;'>${channelBranch}</td></tr><tr><td style='padding:8px 12px;background:#f7f9fc;border:1px solid #e3e8ef;color:#5a6b7d;white-space:nowrap;'>發生時間</td><td style='padding:8px 12px;border:1px solid #e3e8ef;'>${occurredAt}</td><td style='padding:8px 12px;background:#f7f9fc;border:1px solid #e3e8ef;color:#5a6b7d;white-space:nowrap;'>風險等級</td><td style='padding:8px 12px;border:1px solid #e3e8ef;'>${riskLevel}</td></tr><tr><td style='padding:8px 12px;background:#f7f9fc;border:1px solid #e3e8ef;color:#5a6b7d;white-space:nowrap;'>來源IP</td><td style='padding:8px 12px;border:1px solid #e3e8ef;'>${sourceIp}</td><td style='padding:8px 12px;background:#f7f9fc;border:1px solid #e3e8ef;color:#5a6b7d;white-space:nowrap;'>狀態</td><td style='padding:8px 12px;border:1px solid #e3e8ef;'>${status}</td></tr><tr><td style='padding:8px 12px;background:#f7f9fc;border:1px solid #e3e8ef;color:#5a6b7d;white-space:nowrap;'>裝置訊息</td><td colspan='3' style='padding:8px 12px;border:1px solid #e3e8ef;'>${deviceInfo}</td></tr></tbody></table><div style='font-size:15px;font-weight:bold;color:#1f3a5f;border-left:4px solid #1f3a5f;padding-left:8px;margin:24px 0 12px 0;'>異常原因與詳細說明</div><table style='width:100%;border-collapse:collapse;font-size:14px;'><tbody><tr><td style='width:130px;padding:8px 12px;background:#f7f9fc;border:1px solid #e3e8ef;color:#5a6b7d;white-space:nowrap;'>異常原因</td><td style='padding:8px 12px;border:1px solid #e3e8ef;'>${description}</td></tr><tr><td style='padding:8px 12px;background:#f7f9fc;border:1px solid #e3e8ef;color:#5a6b7d;white-space:nowrap;'>詳細說明</td><td style='padding:8px 12px;border:1px solid #e3e8ef;white-space:pre-wrap;'>${detailDescription}</td></tr></tbody></table><div style='font-size:15px;font-weight:bold;color:#1f3a5f;border-left:4px solid #1f3a5f;padding-left:8px;margin:24px 0 12px 0;'>處理資訊</div><table style='width:100%;border-collapse:collapse;font-size:14px;'><tbody><tr><td style='width:130px;padding:8px 12px;background:#f7f9fc;border:1px solid #e3e8ef;color:#5a6b7d;white-space:nowrap;'>是否已自動處理</td><td style='padding:8px 12px;border:1px solid #e3e8ef;'>${autoProcess}</td></tr><tr><td style='padding:8px 12px;background:#f7f9fc;border:1px solid #e3e8ef;color:#5a6b7d;white-space:nowrap;'>是否自動結案</td><td style='padding:8px 12px;border:1px solid #e3e8ef;'>${autoClose}</td></tr></tbody></table></div><div style='padding:16px 24px;background:#f7f9fc;border-top:1px solid #e3e8ef;font-size:12px;color:#8a97a6;'></div></div></div>", 5),
                item("exceptionNotifyMsg", "smsTemplate", "【臺銀人壽異常監控平台】異常事件通知\n事件編號：${eventNo}\n系統平臺：${systemType}\n異常原因：${description}\n詳細說明：${detailDescription}\n是否已自動處理：${autoProcess}\n是否自動結案：${autoClose}", 6));
    }

    private static ConfigDictionary item(String type, String code, String label, int sort) {
        ConfigDictionary item = new ConfigDictionary();
        item.setType(type);
        item.setCode(code);
        item.setLabel(label);
        item.setSort(sort);
        return item;
    }
}