# NEXORA Blood Devourer

Bedrock resource-pack source for the custom NEXORA boss entity `nexora:blood_devourer`.

Includes idle and walking cycles, a claw-swipe attack, ground-slam, hurt and death clips. The runtime controller now routes stationary attacks into the slam animation and activates hurt/death states when the entity state changes.

The slam attack also creates three expanding damaging shockwave rings after the initial impact. Ring radii and bonus damage are configurable in the plugin `config.yml`.

Build output: `NEXORA_BloodDevourer.mcpack`.


Texture palette expanded in pack version 1.0.24: burgundy, violet, teal, blue, moss, ember-orange and ivory materials.
 

Version 1.0.24 enlarges the creature by 25% and adds layered brow, cheek, fang, forearm, shin, neck and spine geometry. Materials are now coordinated around muted blood-red flesh, charcoal armor, aged bone and subdued teal accents.


Version 1.0.25 connects the previously unused slam, hurt and death animations to the runtime controller. The plugin now warns players before the ground slam and escalates into blood fury at 65% health and final frenzy at 30% health, increasing movement speed, damage, reach and shockwave count.


## Version 1.0.26 — Molten symbiote redesign

The full texture atlas is redesigned around near-black living symbiote tissue, deep oxblood shadows and restrained molten orange-red channels, like lava flowing beneath a dark surface. Armor is matte obsidian; horns, claws and bone growths use scorched keratin rather than bright ivory; wounds have dark recessed centers with hot edges. Every cube face receives its own UV island with a five-pixel extruded gutter to prevent neighboring textures bleeding into it. The atlas is generated at 2048x2048 for sharper details. There are no unrelated teal, blue, violet or green material blocks.


## Version 1.0.27 — Anatomical texture refinement

The texture generator now gives living flesh stronger branching molten channels while keeping obsidian armor to rare hairline heat fractures. Horns, claws and bone growths no longer receive broad lava stripes. Added restrained muscle-fiber relief and fine anatomical striation to the head, torso, arms and legs, preserving the near-black symbiote palette.


## Version 1.0.29 — Demon form

Added a pair of huge ragged bat-like wings with separated membrane panels, intentional tears and dark keratin support ribs. Added four long segmented symbiote tendrils emerging from the back, with hooked tips and a silhouette inspired by predatory extra limbs. New dedicated materials keep the membranes deep wine-black, ribs scorched charcoal and tendrils near-black with molten red-orange veins. Geometry bounds were expanded for the larger silhouette.


В 1.0.29 крылья переработаны в веерообразные перепонки с рваными краями; костяные рёбра двигаются вместе с крыльями, добавлены анимации ходьбы и покоя.


## Version 1.0.30 — Lava demon weapon

Added a massive two-handed-looking volcanic great axe attached to the right hand. Its jagged obsidian blade has a molten orange-red fuller, hooked cutting edges, a reinforced grip and a long dark haft. The weapon follows the right-arm walk and attack animations.


## Version 1.0.31 — Combat animation overhaul

Rebuilt the idle and walk cycles with heavier body weight, alternating gait, weapon-arm counter-swing, wing flex and independent motion across all four back tendrils. The great-axe attack now has a longer wind-up, committed cross-body strike and recovery. Ground slam includes a clear anticipation, impact recoil and a simultaneous wing/tendril shockwave flourish. Hurt and death clips also animate the creature's silhouette rather than only the torso.
