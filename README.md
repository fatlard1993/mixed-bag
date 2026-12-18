# Mixed Bag

<a href="https://fatlard1993.github.io/ender-index/mod/github/fatlard1993/mixed-bag"><img src="https://fatlard1993.github.io/ender-index/badge.svg" alt="Get it on ender index"></a>

Mixing, a bundle enchantment that places the blocks inside at random, as many of each as it holds, or in a pattern you set.

![A wall laid at random from one bag of thirty-two stone, sixteen cobblestone and sixteen mossy cobblestone](screenshots/wall.jpg)

## Mixing

Fill a bundle with blocks, put Mixing on it, and every right-click on a block places one from the bag at random. The mix is just what is in it: thirty-two stone, sixteen cobblestone and sixteen mossy cobblestone lay a wall half stone and a quarter each of the others, weathered without juggling the hotbar on every click. Each block placed comes out of the bag; refill it the way you fill any bundle.

Anything in the bag that is not a block stays put. A bundle without Mixing is a bundle, exactly as before, and a right-click in the air still tips one out.

## Patterns

With [Pandorical](https://github.com/fatlard1993/pandorical) installed, sneak and right-click in the air with the bag to open its settings:

![The settings screen: Pattern chosen over Random, a pattern of stone, stone, mossy cobblestone, stone, stone, cobblestone, and the bag's three blocks below it with their counts](screenshots/settings.jpg)

- **Random or Pattern**: Random is the mix described above. Pattern lays the pattern's blocks in order, looping. Switching back to Random keeps the pattern for later.
- **The pattern**, up to eighteen steps. Click a step to take it out, or **Clear** to empty it. The step laid next has a green mark; one the bag has none of has a red mark.
- **In the bag**: every kind of block in it, with how many. Click one to add it to the end of the pattern, which switches the bag to Pattern.

Stone, stone, mossy cobblestone puts the moss in every third block. A step whose block the bag has run out of is skipped, and when it has none of the pattern's blocks the click places nothing and says so. The pattern and how far along it you are live on the bag, so it picks up where it left off.

## Getting it

Mixing comes the way an ordinary enchantment comes:

- **The enchanting table**: bundles are enchantable here, and Mixing is the one enchantment a bundle takes.
- **Treasure**: enchanted books in loot chests.
- **Librarians**: on the enchanted books villagers trade.

An anvil puts a Mixing book on a bundle as well.

## For server owners

### Players without a mod

Installed on the server, with [Fabric API](https://modrinth.com/mod/fabric-api). Enchantments are data, sent to every client when it joins, so a vanilla client sees Mixing on the bundle and the blocks it places, random or patterned, and needs nothing installed. The settings screen is drawn by [Pandorical](https://github.com/fatlard1993/pandorical), which is suggested rather than required: setting a pattern needs it on the server and on the client. A player without it who sneak-uses the bag is told so, and the bag goes on laying whatever it was set to, at random if it was never set. A vanilla client does not know the bag places blocks, and goes on to use it as a bundle straight after; that use is refused, so the rest of the bag stays in it.

### License

MIT, see [LICENSE](LICENSE).
