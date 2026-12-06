package org.wolvitor.dtos.Campaign;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class CampaignDTO {
    private Long id;

    private String name;

    private String passcode;

    private Long ownerId;

    private List<Long> userIds;

    private List<Long> coOwnerIds;
}
