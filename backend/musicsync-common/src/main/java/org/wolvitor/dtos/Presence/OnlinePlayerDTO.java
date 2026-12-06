package org.wolvitor.dtos.Presence;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class OnlinePlayerDTO {
    private Long userId;
    private String name;
    private boolean dungeonMaster;
}
