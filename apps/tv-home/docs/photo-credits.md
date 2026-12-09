# Wallpaper photos

Both photos are Wikimedia Commons Featured Pictures, cropped to 1920x1080 for `assets/`.

| File | Photo | Author | License |
|---|---|---|---|
| `assets/everest.jpg` | [Sunset view of Everest](https://commons.wikimedia.org/wiki/File:Sunset_view_of_Everest.jpg) | Nir B. Gurung | CC BY-SA 4.0 |
| `assets/lake.jpg` | [Isaac Lake during golden hour, moments before a storm](https://commons.wikimedia.org/wiki/File:Isaac_Lake_during_golden_hour,_moments_before_a_storm_(DSCF2631).jpg) | Trougnouf | CC BY 4.0 |

# Live wallpapers

Video loops from Wikimedia Commons, re-encoded for the TV: a calm stretch of each clip, slowed 1.5x with
motion-compensated frame interpolation back to 30 fps (`minterpolate`), a 2 s crossfade from the end into the start
so the loop has no seam, 1920x1080 HEVC Main without audio (`libx265 -crf 24`, VBV 3.5 Mbps). They ship in
`assets/live-<name>.mp4` (kept out of git) and play from the APK with the hardware decoder.

| File | Video | Author | License |
|---|---|---|---|
| `assets/live-aurora.mp4` | [Alaskan Aurora Time Lapse (SVS15077).webm](https://commons.wikimedia.org/wiki/File:Alaskan_Aurora_Time_Lapse_(SVS15077).webm) | NASA's Scientific Visualization Studio | Public domain |
| `assets/live-ocean.mp4` | [Ocean surface waves.ogv](https://commons.wikimedia.org/wiki/File:Ocean_surface_waves.ogv) | Mostafameraji | CC0 |
| `assets/live-clouds.mp4` | [Lenticular cloud over Longs Peak, Colorado (time lapse).ogv](https://commons.wikimedia.org/wiki/File:Lenticular_cloud_over_Longs_Peak,_Colorado_(time_lapse).ogv) | Stepleton | CC0 |
| `assets/live-desert.mp4` | [Cloud timelapse in New Mexico.webm](https://commons.wikimedia.org/wiki/File:Cloud_timelapse_in_New_Mexico.webm) | John Fowler | CC BY 2.0 |
| `assets/live-mist.mp4` | [Timelapse 2025 Kinnaur Monsoon.webm](https://commons.wikimedia.org/wiki/File:Timelapse_2025_Kinnaur_Monsoon.webm) | Dfromhimalayas | CC BY 4.0 |
| `assets/live-jelly.mp4` | [Jellyfish at Monterey Bay Aquarium 4 2017-11-21.webm](https://commons.wikimedia.org/wiki/File:Jellyfish_at_Monterey_Bay_Aquarium_4_2017-11-21.webm) | FASTILY | CC BY-SA 4.0 |
| `assets/live-sunset.mp4` | [Second Glow (video).webm](https://commons.wikimedia.org/wiki/File:Second_Glow_(video).webm) | John Fowler | CC BY 2.0 |
| `assets/live-joshua.mp4` | [Timelapse Joshua Tree Clouds and Sunset Near West Entrance.webm](https://commons.wikimedia.org/wiki/File:Timelapse_Joshua_Tree_Clouds_and_Sunset_Near_West_Entrance.webm) | see the file page | Public domain |
| `assets/live-reef.mp4` | [Tropical Fish Banner Fish on Coral Reef.webm](https://commons.wikimedia.org/wiki/File:Tropical_Fish_Banner_Fish_on_Coral_Reef.webm) | underwatercam | CC BY 3.0 |
| `assets/live-snow.mp4` | [Snow crystals scintillate over Bear Creek.webm](https://commons.wikimedia.org/wiki/File:Snow_crystals_scintillate_over_Bear_Creek.webm) | Extemporalist | CC0 |

# News logos

`assets/logo-agencia.png`, `assets/logo-bbc.png` and `assets/logo-tecnoblog.png` are the sites' own icons
(favicon / touch icon), scaled to 48x48, shown only to name the source of each headline.
