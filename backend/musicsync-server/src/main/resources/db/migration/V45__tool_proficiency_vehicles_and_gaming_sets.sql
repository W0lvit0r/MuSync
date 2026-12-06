-- The PHB backgrounds (Folk Hero, Sailor, Soldier; Criminal, Noble, Soldier)
-- need the two vehicle kinds and the Dragonchess / Three-Dragon Ante sets.
-- character_tool_proficiencies is the only table whose CHECK lists the
-- ToolProficiency constants (V1, rewritten by V36); it is rewritten the same
-- way, NOT VALID like V36, since every existing row already satisfies it.
ALTER TABLE character_tool_proficiencies DROP CONSTRAINT IF EXISTS character_tool_proficiencies_proficiency_check;
ALTER TABLE character_tool_proficiencies ADD CONSTRAINT character_tool_proficiencies_proficiency_check
    CHECK (proficiency IN ('ALCHEMISTS_SUPPLIES', 'BREWERS_SUPPLIES', 'CALLIGRAPHERS_SUPPLIES', 'CARPENTERS_TOOLS',
        'CARTOGRAPHERS_TOOLS', 'COBBLERS_TOOLS', 'COOKS_UTENSILS', 'GLASSBLOWERS_TOOLS', 'JEWELERS_TOOLS',
        'LEATHERWORKERS_TOOLS', 'MASONS_TOOLS', 'PAINTERS_SUPPLIES', 'POTTERS_TOOLS', 'SMITHS_TOOLS', 'TINKERS_TOOLS',
        'WEAVERS_TOOLS', 'WOODCARVERS_TOOLS', 'DICE_SET', 'PLAYING_CARD_SET', 'BAGPIPES', 'DRUM', 'DULCIMER', 'FLUTE',
        'LUTE', 'LYRE', 'HORN', 'PAN_FLUTE', 'SHAWM', 'VIOL', 'NAVIGATORS_TOOLS', 'THIEVES_TOOLS', 'HERBALISM_KIT',
        'DISGUISE_KIT', 'FORGERY_KIT', 'POISONERS_KIT', 'VEHICLES_LAND', 'VEHICLES_WATER', 'DRAGONCHESS_SET',
        'THREE_DRAGON_ANTE_SET')) NOT VALID;
