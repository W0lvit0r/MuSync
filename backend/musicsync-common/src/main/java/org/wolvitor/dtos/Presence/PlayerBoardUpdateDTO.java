package org.wolvitor.dtos.Presence;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class PlayerBoardUpdateDTO {
    private List<OnlinePlayerDTO> players;
}
