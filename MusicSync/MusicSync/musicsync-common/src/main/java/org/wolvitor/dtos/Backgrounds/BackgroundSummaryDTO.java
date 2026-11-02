package org.wolvitor.dtos.Backgrounds;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// A background in a list; global: campaignId is null, so it is read-only.
@Getter
@Setter
@NoArgsConstructor
public class BackgroundSummaryDTO {
    private Long id;
    private String name;
    private boolean global;
}
