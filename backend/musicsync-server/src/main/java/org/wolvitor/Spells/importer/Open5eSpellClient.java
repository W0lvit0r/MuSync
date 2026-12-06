package org.wolvitor.Spells.importer;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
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

    private static final int CONNECT_TIMEOUT_MS = 5_000;
    private static final int READ_TIMEOUT_MS = 30_000;

    private final RestClient restClient;

    // Built from Boot's auto-configured builder rather than
    // RestClient.create(), so the outbound call gets explicit timeouts --
    // the default factory waits indefinitely, which would hang the import
    // request thread if Open5e stops responding mid-pagination.
    public Open5eSpellClient(RestClient.Builder restClientBuilder) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT_MS);
        requestFactory.setReadTimeout(READ_TIMEOUT_MS);
        this.restClient = restClientBuilder.requestFactory(requestFactory).build();
    }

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
