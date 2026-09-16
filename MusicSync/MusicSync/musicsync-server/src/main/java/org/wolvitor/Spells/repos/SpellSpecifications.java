package org.wolvitor.Spells.repos;

import org.springframework.data.jpa.domain.Specification;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.enums.SpellSchool;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// Built as a Specification rather than a single @Query with
// "(:param IS NULL OR ...)" clauses: on PostgreSQL an untyped null bound
// into lower(...)/concat(...) fails with "could not determine data type of
// parameter". Only the filters actually supplied become predicates.
public final class SpellSpecifications {

    private static final char LIKE_ESCAPE = '\\';

    private SpellSpecifications() {
    }

    public static Specification<Spell> search(Long campaignId, String name, Integer level, SpellSchool school) {
        List<Specification<Spell>> parts = new ArrayList<>();
        parts.add(visibleInCampaign(campaignId));
        if (name != null && !name.isBlank()) {
            parts.add(nameContains(name.trim()));
        }
        if (level != null) {
            parts.add(hasLevel(level));
        }
        if (school != null) {
            parts.add(hasSchool(school));
        }
        return Specification.allOf(parts);
    }

    // Global spells (campaignId IS NULL) plus this campaign's homebrew.
    static Specification<Spell> visibleInCampaign(Long campaignId) {
        return (root, query, cb) -> cb.or(
                cb.isNull(root.get("campaignId")),
                cb.equal(root.get("campaignId"), campaignId));
    }

    static Specification<Spell> nameContains(String name) {
        String pattern = "%" + escapeLike(name.toLowerCase(Locale.ROOT)) + "%";
        return (root, query, cb) -> cb.like(cb.lower(root.get("name")), pattern, LIKE_ESCAPE);
    }

    static Specification<Spell> hasLevel(int level) {
        return (root, query, cb) -> cb.equal(root.get("level"), level);
    }

    static Specification<Spell> hasSchool(SpellSchool school) {
        return (root, query, cb) -> cb.equal(root.get("school"), school);
    }

    private static String escapeLike(String value) {
        return value
                .replace(String.valueOf(LIKE_ESCAPE), "" + LIKE_ESCAPE + LIKE_ESCAPE)
                .replace("%", LIKE_ESCAPE + "%")
                .replace("_", LIKE_ESCAPE + "_");
    }
}
