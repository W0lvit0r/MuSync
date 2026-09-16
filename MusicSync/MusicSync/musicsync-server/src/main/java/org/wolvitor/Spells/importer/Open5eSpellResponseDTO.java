package org.wolvitor.Spells.importer;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class Open5eSpellResponseDTO {
    private Integer count;
    private String next;
    private String previous;
    private List<Open5eSpellDTO> results;
}
