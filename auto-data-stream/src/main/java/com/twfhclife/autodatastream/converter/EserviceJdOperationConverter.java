package com.twfhclife.autodatastream.converter;

import com.twfhclife.autodatastream.config.DroolsConfig;
import com.twfhclife.autodatastream.handler.CommonLogRuleHandler;
import com.twfhclife.autodatastream.model.EserviceJdOperationInfo;
import com.twfhclife.autodatastream.model.LogEntry;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;


@Component
public class EserviceJdOperationConverter implements BizDocumentConverter {

    @Override
    public String bizName() {
        return DroolsConfig.BIZ_ESERVICE_JD_OPERATION;
    }

    @Override
    public Object convert(LogEntry entry) {
        if (entry == null || !StringUtils.equals(bizName(), entry.getBizName())) {
            return entry;
        }
        EserviceJdOperationInfo info = new EserviceJdOperationInfo();
        info.setAccount(entry.getAttributes().get(CommonLogRuleHandler.prefixOf(bizName()) + "account"));
        info.setName(entry.getAttributes().get(CommonLogRuleHandler.prefixOf(bizName()) + "name"));
        info.setChannelBranch(entry.getAttributes().get(CommonLogRuleHandler.prefixOf(bizName()) + "channel_branch"));
        info.setSourceIp(entry.getAttributes().get(CommonLogRuleHandler.prefixOf(bizName()) + "source_ip"));
        info.setDeviceInfo(entry.getAttributes().get(CommonLogRuleHandler.prefixOf(bizName()) + "device_info"));
        info.setAction(entry.getAttributes().get(CommonLogRuleHandler.prefixOf(bizName()) + "action"));
        info.setOperationTime(entry.getAttributes().get(CommonLogRuleHandler.prefixOf(bizName()) + "time"));
        info.setActionContent(entry.getAttributes().get(CommonLogRuleHandler.prefixOf(bizName()) + "action_content"));
        info.setActionResult(entry.getAttributes().get(CommonLogRuleHandler.prefixOf(bizName()) + "action_result"));
        info.setFunctionScreen(entry.getAttributes().get(CommonLogRuleHandler.prefixOf(bizName()) + "function_screen"));
        info.setTimeMillis(entry.getTimeMillis());
        return info;
    }
}
