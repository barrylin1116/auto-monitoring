package com.twfhclife.autonotify.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;


@Builder
@AllArgsConstructor
@NoArgsConstructor
@Data
public class SmsJsonContentDto {

    private String mobile;

    private String content;

    private String realTime;

    private String executeDate;
}
