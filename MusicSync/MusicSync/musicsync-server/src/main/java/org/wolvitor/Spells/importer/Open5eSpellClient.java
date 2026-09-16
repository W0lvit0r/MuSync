package org.wolvitor.Spells.importer;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;

@Component
public class Open5eSpellClient {

    // srd-2014 = "System Reference Document 5.1" -- the only Open5e
    // document licensed for this kind of reuse, per the epic.
    private static final String INITIAL_URL =
            "https://api.open5e.com/v2/spells/?document__key=srd-2014";

    private final RestClient restClient = RestClient.create();

    public List<Open5eSpellDTO> fetchAllSrdSpells() {
        List<Open5eSpellDTO> spells = new ArrayList<>();
        String url = INITIAL_URL;
        while (url != null) {
            Open5eSpellResponseDTO page = restClient.get()
                    .uri(url)
                    .retrieve()
                    .body(Open5eSpellResponseDTO.class);
            if (page == null || page.getResults() == null) {
                break;
            }
            spells.addAll(page.getResults());
            url = page.getNext();
        }
        return spells;
    }
}
