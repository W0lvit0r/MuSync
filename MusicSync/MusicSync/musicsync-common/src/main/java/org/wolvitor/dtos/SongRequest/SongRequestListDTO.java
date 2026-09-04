package org.wolvitor.dtos.SongRequest;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SongRequestListDTO {
    private List<SongRequestDTO> requests;
}
