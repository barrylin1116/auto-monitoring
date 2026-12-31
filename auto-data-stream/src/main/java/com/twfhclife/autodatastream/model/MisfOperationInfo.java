package com.twfhclife.autodatastream.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MisfOperationInfo {

    private String account;

    private String name;

    private String channelBranch;

    private String sourceIp;

    private String deviceInfo;

    private String operationTime;

    private String functionScreen;

    private String action;

    private String actionContent;

    private String actionResult;

    private String url;

    private long timeMillis;
}
