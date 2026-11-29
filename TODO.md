# Roadmap
x - done
^ - Nearly done
~ - inprogress

[x] StatEngine
    [x] Player health override system, needs to only activate when given a consumer made attachment for health
[ ] Chest Menu system
[ ] Combat system
  [ ] Damage calc
  [ ] Mob wrapper
  [ ] mixin intercepts
  [ ] mob AI
  [ ] Bosses
    [ ] Boss AI
    [ ] Boss health bar
[ ] Loot System
    [ ] loot pool system, support weights, multi roll, and draw time weighting (chance multiplier)
[ ] Transient Dimension system
    [ ] register rpgengine:transient_dimension
    [ ] cleanup system
    [ ] generation utils?
[ ] Storage Dimension system to store structures
    [ ] register rpgengine:storage_dimension
    [ ] need to assign plots to each structure
    - also need an id system for each structure, probably a JSON file in resources that maps out structures
    - need to have an id for dimension too, to make sure the JSON file and dimension are in sync
[x] Item System
    [x] needs to support custom data in the item, should integrate with stat engine to allow items to affect stats
    [ ] item requirements
    [ ] recursive requirement solver
[ ] VFX engine
    [ ] in world rendering
        [ ] shader based,
        [ ] texture based,
        [ ] solid color shapes,
        [ ] custom models,
        [ ] animated models / textures
[ ] Additional Inventory system
[ ] Currency system
    - multi currency
    - decimal or whole
[ ] Shop system
    - integrate with currency system
    - JSON file in resources to define shops
[ ] NPC system
    - Wrapper around entities, has interactions, and a dialoque system
[ ] Cutscenes
    - Can take camera control, move player/npcs/mobs
    - block displays, vfx, sfx, particles
    - transient npcs during cutscene, to make npc move optional
[ ] Projectile Helpers
[ ] 
[ ] 
[ ] 
[ ] 
