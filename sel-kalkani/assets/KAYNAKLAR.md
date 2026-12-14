# Görsellerin ve seslerin kaynakları

Bu klasördeki bütün görseller ve sesler CC0 (kamu malı) lisanslıdır. Her türlü projede serbestçe kullanılabilir, isim vermek gerekmez.

| Dosya | Kaynak | Ne yapıldı |
|---|---|---|
| cimen.jpg | ambientCG Grass004 (GitHub aynası: zuujis-cc0/ambientcg-materials-grass) | 512 piksele küçültüldü, biraz aydınlatıldı |
| toprak.jpg | ambientCG Gravel003 (zuujis-cc0/ambientcg-materials-gravel) | 512 piksele küçültüldü |
| kaya_zemin.jpg | ambientCG Gravel020 (zuujis-cc0/ambientcg-materials-gravel) | 512 piksele küçültüldü, karartıldı |
| agac_cam_a.png, agac_cam_b.png | Poly Haven pine_tree_01 3D modeli (zuujis-cc0/polyhaven-models-nature-4) | three.js ile tam üstten render edildi, aydınlatıldı |
| agac_yaprak_a.png | Poly Haven tree_small_02 (zuujis-cc0/polyhaven-models-nature-5) | Üstten render edildi |
| agac_yaprak_b.png | Poly Haven island_tree_02 (zuujis-cc0/polyhaven-models-nature-2) | Üstten render edildi |
| kaya_a.png | Poly Haven boulder_01 (zuujis-cc0/polyhaven-models-nature) | Üstten render edildi |
| kaya_b.png | Poly Haven namaqualand_boulder_02 (zuujis-cc0/polyhaven-models-nature-3) | Üstten render edildi |
| kaya_c.png | Poly Haven stone_01 (zuujis-cc0/polyhaven-models-nature-5) | Üstten render edildi |
| kaya_volkan.png | Poly Haven rock_07 (zuujis-cc0/polyhaven-models-nature-5) | Üstten render edildi |
| kaya_gri.png | Poly Haven moon_rock_03 (zuujis-cc0/polyhaven-models-nature-3) | Üstten render edildi |
| ev_kirmizi.png, ev_turuncu.png, ev_gri.png, ev_kiremit.png | ambientCG RoofingTiles006, 011A, 013A, 014A çatı dokuları ve PaintedPlaster004, 006, 017, 018 sıva dokuları (zuujis-cc0/ambientcg-materials-roofing-tiles, zuujis-cc0/ambientcg-materials-painted-plaster) | Bu dokularla three.js'te basit bir ev modeli kurulup yukarıdan render edildi |
| ev_yanik.png | Aynı ev modeli | Kömürleşmiş malzemeler ve çökmüş çatıyla render edildi |
| volkan.webp | Poly Haven rock_ground ve burned_ground_01 dokuları (zuujis-cc0/polyhaven-textures-ground-and-terrain-4, zuujis-cc0/polyhaven-textures-ground-and-terrain), ambientCG Rock006 (zuujis-cc0/ambientcg-materials-rock) | Bu dokularla three.js'te yükseklik haritasından bir volkan dağı (krater, lav gölü, lav yarığı, erozyon oyuntuları) kurulup 18° eğik açıyla yukarıdan render edildi. Lav dokusu kodla üretildi |

## Hayvanlar (assets/hayvan)

Quaternius'un CC0 hayvan modelleri (OpenGameArt; GitHub aynası zuujis-cc0/opengameart-quaternius-3d-art). Modellerde renk yoktu, renkleri biz boyadık. Her biri three.js'te kendi animasyonuyla oynatılıp tam üstten 8 kare olarak render edildi.

| Dosya | Model | Ne yapıldı |
|---|---|---|
| kurt.png | Animal Pack Vol.2 / Wolf (yürüme animasyonu) | Gri kurt rengi, koyu sırt |
| ayi.png | Aynı kurt modeli | Bu pakette ayı yok: kurt modeli gövdesi genişletilip kuyruğu ve burnu kısaltılarak ayıya çevrildi, kahverengiye boyandı |
| kartal.png | Animal Pack Vol.2 / Eagle (uçma animasyonu) | Kahverengi kanat, beyaz baş ve kuyruk |
| karga.png | Animals Pack / bird (kanat çırpma animasyonu) | Siyah karga rengi |


Hepsi OpenGameArt'tan, GitHub aynaları zuujis-cc0/opengameart-sound-effect ve zuujis-cc0/opengameart-music depolarında. Kırpıldı, tek kanala indirildi, döngüler dikişsiz olacak şekilde uçları karıştırıldı, MP3'e çevrildi.

| Dosya | Asıl ses | Oyunda |
|---|---|---|
| lav.mp3 | general-household-sound-effects / boilingwater01.wav (yavaşlatıldı, tizleri kesildi) | Akan lavın fokurtusu |
| ates.mp3 | some-sounds-0 / fire seamless.wav | Yanan çimenler ve evler |
| su.mp3 | amb-rain-loop-2 / amb_rain2.ogg (bası kesildi) | Su püskürten taretler |
| ruzgar.mp3 | air-whoosh / whoosh2_0.wav | Rüzgar, kasırga, fırtına |
| buz.mp3 | 150-combat-sound-effects / Ice Spell Impact 1 | Buz atışı |
| tas.mp3 | 150-combat-sound-effects / BreakGlass_01 | Magmanın taşlaşması, çığ |
| bomba.mp3 | various-sound-effects-0 / dull_explosion.wav | Bomba düşüşü |
| gurleme.mp3 | low-rumbling / low-rumbling-176033.mp3 | Dev lav seli, köye ulaşan lav |
| tiss.mp3 | 25-sounds-from-avalanche-minigame / splash.ogg | Soğuyan magma, su balonu |
| alev.mp3 | 150-combat-sound-effects / Fire Spell Impact 1 | Evin alev alması, taretin yanması |
| evrim.mp3 | 150-combat-sound-effects / Healing Spell Impact 1 | Taret birleşmesi |
| zafer.mp3 | level-complete-splash / levelcompletesplash_0.wav | Dalga bitti |
| tik.mp3, kur.mp3 | 5-blip-ui-sound-effects / blipUI1, blipUI3 | Seçme, kurma, yükseltme |
| karga.mp3 | crow / crow_0.ogg | Karga sürüsü |
| uluma.mp3 | 25-sounds-from-avalanche-minigame / howl.ogg | Kurt uluması |
| hirlama.mp3 | dog-growl / dog-growl.ogg (kalınlaştırıldı) | Kaçan ayı |
| kartal.mp3 | various-sound-effects-0 / snd_birdscream.wav | Kartal çığlığı |
| muzik.mp3 | dark-forcesloop / dark_forces_loop_0.mp3 (opengameart-music-14) | Arka plan müziği |
| kilic.mp3 | Kenney Impact Sounds / impact_metal_light_001 | Kılıç vuruşu, cin bıçağı |
| yumruk.mp3 | Kenney Impact Sounds / impact_punch_heavy_000 | Golem yumruğu |
| balta.mp3, ok.mp3, para.mp3, adim.mp3 | Kenney RPG Audio / chop, draw_knife_1, handle_coins, footstep_grass (Impact Sounds) | Balta, arbalet, asker çağırma, emir |
| atestopu.mp3 | 150-combat-sound-effects / Fire Spell Impact 1 | Ateş büyücüsünün ateş topu |

## Askerler ve lav canavarları (CC0)

`birlik/*.png`: **KayKit Adventurers Character Pack 1.0** (Kay Lousberg, www.kaylousberg.com, CC0),
https://github.com/KayKit-Game-Assets/KayKit-Character-Pack-Adventures-1.0 . Şövalye (Knight), Okçu (Rogue_Hooded),
Barbar (Barbarian); lav cini (Rogue), lav golemi (Barbarian) ve ateş büyücüsü (Mage) aynı modellere bazalt/lav çatlağı
dokusu giydirilerek yapıldı. Modellerin kendi animasyonlarından (Idle, Walking_A, saldırı, Death_A) 5 yön × 8 kare render edildi.

## Kahraman: Kurt Binicisi (CC0)

`birlik/kahraman.webp`: kurt **Quaternius "Ultimate Animated Animals"** paketinden (CC0, https://quaternius.com ,
poly.pizza; GitHub kopyası mpark070/blender-render-farm `studio/blender/animals/Wolf.glb`), binici KayKit Barbarian (CC0).
Binici kurdun gövde kemiğine oturtuldu, eyer örtüsü eklendi; Idle, Gallop, Attack ve Death animasyonlarından 5 yön × 8 kare render edildi.

## Kahraman: Buz Büyücüsü (CC0)

`birlik/buzbuyucu.webp`: **KayKit Adventurers** Mage modeli (CC0, yukarıdaki paket), asası (2H_Staff) ile;
Idle, Walking_A, Spellcast_Shoot ve Death_A animasyonlarından 5 yön × 8 kare render edildi. Lav Titanı boss'u lav golemi
görselinin büyütülmüş halidir (ek dosya yok).

## Setler (CC0)

`set.webp`: Three.js ile modellenip render edildi. Dokular Poly Haven'dan (CC0, GitHub zuujis-cc0 kopyaları):
bark_brown_02 (ahşap çit), defense_wall (taş duvar), castle_wall_varriation (kale duvarı).

## Yeni birlikler, canavarlar ve köylüler (CC0)

Quaternius modelleri (CC0, https://quaternius.com), GitHub kopyası electronstudio/rlzero (`examples/data/models`):
- `birlik/mizrak.webp`: RPG Character Pack, Warrior (kılıç yerine mızrak ve kalkan eklendi)
- `birlik/rahibe.webp`: RPG Character Pack, Cleric
- `birlik/yarasa.webp`: Animated Monsters, Bat (ateş renklerine boyandı)
- `birlik/balcik.webp`: Animated Monsters, Slime (lav dokusu giydirildi)
- `birlik/koyluE.webp`, `birlik/koyluK.webp`: LowPoly Animated Characters, Worker_Male ve Worker_Female

`birlik/top.webp` (top arabası) three.js ile kodla modellendi. Lav solucanı oyunda parça parça çiziliyor.

Kenney ses paketleri (CC0): https://kenney.nl , GitHub kopyaları Boyquotes/kenney-rpg-audio-for-godot ve Boyquotes/kenney-impact-sounds-for-godot.

Asıllar: https://ambientcg.com, https://polyhaven.com ve https://opengameart.org
