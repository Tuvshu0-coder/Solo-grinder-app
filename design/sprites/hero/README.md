# Character art of the Java version

(The Next.js version still uses the older art in `design/sprites/avatar/`.)

Each file is one layer: **64 columns × 100 rows**, one letter per pixel, `.` = see-through, feet on row 96.
The app shows the middle 52 columns; only raised fists reach outside them.

| Folder | What | Draw order |
|---|---|---|
| `outfit/` | clothes with arms, hands, legs and shoes | first |
| `body/base` | face, without hair and eyes | on top of the outfit |
| `eyes/` | eyebrows, eyes and mouth | 10 |
| `extra/` | scarf 25, headphones 45 | |
| `hair/`, `glasses/`, `hat/` | | 30, 40, 50 |

## Animation frames

- Outfits: `NAME` (standing), `NAME-breath`, `NAME-cheer1` to `NAME-cheer5`
- Eyes: `NAME`, `NAME-blink`, `NAME-cheer`

Everything else is drawn once and moves with the head. The timing is in `java/css-src/app.css`.

## Letters

- Skin `S` main, `s` shade, `d` deep, `l` light, `M` mouth, `m` lips
- Hair `H` main, `h` dark, `J` light, `B` eyebrows, `e` short hair over skin
- Eyes `P` eye colour, `p` pupil, `W`/`w` white, `n` lashes
- Clothes `U` main, `u` light, `g` dark, `k` darkest, `L` trim, `K`/`D` sash, `C`/`c` shirt collar and cuffs
- Trousers `T`/`t`/`v`, shoes `F`/`f`/`x`, heel `R`
- Hats, glasses and extras `a` `b` `c` `d`
- `_` rubs out what is underneath (hats use it, so spiky hair doesn't poke through)

The colours are in `java/src/main/java/model/Wardrobe.java`.

## Changing or adding an item

1. Edit the text file, or copy one to a new name (an outfit needs all 7 frames).
   To change a pose or every outfit at once, edit `design/draw-hero.py` and run `python -P design/draw-hero.py`.
   **It overwrites the files it draws**, so use either the script or hand edits for a file, not both.
2. `python -P design/build-app-assets.py` copies the art into `web/SpriteData.java`.
3. New item: add a line to `ITEMS` in `Wardrobe.java`.
