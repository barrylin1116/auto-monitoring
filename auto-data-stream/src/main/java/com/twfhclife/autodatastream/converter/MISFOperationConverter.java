package com.twfhclife.autodatastream.converter;

import com.twfhclife.autodatastream.config.DroolsConfig;
import com.twfhclife.autodatastream.handler.CommonLogRuleHandler;
import com.twfhclife.autodatastream.model.MisfOperationInfo;
import com.twfhclife.autodatastream.model.LogEntry;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class MISFOperationConverter implements BizDocumentConverter {

    @Override
    public String bizName() {
        return DroolsConfig.BIZ_MISF_OPERATION;
    }

    @Override
    public Object convert(LogEntry entry) {
        if (entry == null || !StringUtils.equals(bizName(), entry.getBizName())) {
            return entry;
        }
        String prefix = CommonLogRuleHandler.prefixOf(bizName());
        Map<String, String> attrs = entry.getAttributes();
        MisfOperationInfo info = new MisfOperationInfo();
        info.setAccount(attrs.get(prefix + "account"));
        info.setName(attrs.get(prefix + "name"));
        info.setChannelBranch(attrs.get(prefix + "channel_branch"));
        info.setSourceIp(attrs.get(prefix + "source_ip"));
        info.setDeviceInfo(attrs.get(prefix + "device_info"));
        info.setOperationTime(attrs.get(prefix + "time"));
        info.setFunctionScreen(attrs.get(prefix + "function_screen"));
        info.setAction(attrs.get(prefix + "action"));
        info.setActionContent(attrs.get(prefix + "action_content"));
        info.setActionResult(attrs.get(prefix + "action_result"));
        info.setUrl(attrs.get(prefix + "url"));
        info.setTimeMillis(entry.getTimeMillis());
        return info;
    }
}
