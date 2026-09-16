package org.wolvitor.dtos.ConsentSheet;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.ConsentColor;

// DM-View row. Only emitted for topics with >=1 YELLOW/RED selection -
// all-GREEN (or untouched) topics never appear here.
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class ConsentTopicSummaryDTO {
    private Long topicId;
    private String topicName;
    private ConsentColor worst;
    private ConsentColorCountsDTO counts;
}
