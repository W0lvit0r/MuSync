package org.wolvitor.Classes.startup;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.io.InputStream;
import java.util.function.Supplier;

// Test fixture for the content seeders' "a new version adds a feature to an
// entry that already exists" path: the real seed file, version + 1, with one
// extra GRANTED feature (holding one bonus action) appended to one entry.
// The existing entry is loaded, not created, on that apply -- the case where
// saving it would MERGE and lose the new feature's children.
final class SeedFileWithNewFeature {

    static final String ACTION_NAME = "Seeder Probe Action";

    private SeedFileWithNewFeature() {
    }

    // `entryKeyField` names the entry's key ("sourceKey", or "classKey" for
    // class features); `level` is null for feat parts, which have none.
    static Supplier<Resource> of(String classpathFile, String listField, String entryKeyField, String entryKey,
                                 String featureKey, Integer level) {
        ObjectMapper mapper = new ObjectMapper();
        try (InputStream in = new ClassPathResource(classpathFile).getInputStream()) {
            ObjectNode root = (ObjectNode) mapper.readTree(in);
            root.put("version", root.get("version").asInt() + 1);
            ObjectNode entry = null;
            for (var e : root.get("entries")) {
                if (entryKey.equals(e.get(entryKeyField).asText())) entry = (ObjectNode) e;
            }
            if (entry == null) throw new IllegalArgumentException("no entry " + entryKey);
            ObjectNode feature = mapper.createObjectNode();
            feature.put("sourceKey", featureKey);
            feature.put("name", "Seeder Probe");
            if (level != null) feature.put("level", level);
            feature.put("kind", "GRANTED");
            feature.put("description", "Probe feature added by a newer seed version.");
            feature.putNull("uses");
            feature.putNull("selection");
            feature.putArray("options");
            ObjectNode action = feature.putArray("actions").addObject();
            action.put("name", ACTION_NAME);
            action.put("description", "Probe.");
            action.put("actionType", "BONUS_ACTION");
            action.put("attack", false);
            action.putNull("mainAbility");
            action.putNull("range");
            action.putNull("durationAmount");
            action.putNull("durationUnit");
            action.put("useCost", 1);
            action.putArray("damages");
            feature.putArray("passives");
            feature.putNull("curationNote");
            ((ArrayNode) entry.get(listField)).add(feature);
            byte[] bytes = mapper.writeValueAsBytes(root);
            return () -> new ByteArrayResource(bytes);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
