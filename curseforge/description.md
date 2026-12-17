## BulkMine

※日本語の説明はページ下部にあります。

A bulk-breaking mod that digs stone and dirt in bulk and fells whole trees.

![The settings dial](screenshots/dial.png)

- **Tap `V`** to cycle ON (3) → ON (5) → OFF. **Hold `V`** for a dial with every setting.
- **Always know the state**: a readout in the corner always shows "Bulk ON:3" or "Bulk OFF", so you never keep digging with it on by mistake.
- **Tools don't suddenly break**: while bulk mining, durability stops at 1 and you get a warning and a sound.
- **Only what you meant**: blocks that would not drop anything (diamond ore with a stone pickaxe, for example) are left in place. Neighbouring trees of another kind and leaves you placed as decoration are never caught up.
- **No new items or recipes**: it only extends how your existing tools behave.

![Tap V: OFF, ON:3, ON:5](screenshots/toggle-cycle.png)

---

### 🎛️ Settings dial

Hold `V` and the dial opens. Point at a setting and let go of `V` to apply it. Right-click or Esc closes it.

Click an item instead and it changes right away while the dial stays open, so you can change several settings in one go.

![Using the dial](screenshots/dial.gif)

| Item | What it does |
|---|---|
| **Size** | OFF → 3 → 5, the same as a tap of `V` |
| **Dig below** | Also takes the layers below the block you hit: the bottom of the cube, a tree's stump and roots |
| **Same kind only** | The cube takes only blocks like the one you hit; felling takes only the tree's own leaves |
| **Sneaking only** | Bulk breaks only while you sneak |
| **Status line** | Shows or hides the readout in the corner |
| **Add block** | Sets which tools bulk break the block in your hand (operators) |

**Add block** works on the block in your hand. Let go over it and the block is set up for the tools the game counts as right for it. Click it instead and a list of five tools (pickaxe, shovel, axe, hoe, shears) opens beside the dial: each click applies at once. Untick them all to take the block off. Blocks from other mods are added the same way.

![Choosing tools for the block in hand](screenshots/dial-add-block.png)

---

### ✨ What it breaks

#### ⛏️ Cube mining

Mines a cube centred on the block you hit (3×3×2 by default, leaving out the layers below that block). Stone, ores and the like with a pickaxe; dirt, sand and gravel with a shovel; moss and sculk with a hoe.

![Cube mining](screenshots/stone.gif)

#### 🪓 Tree felling

Hit a log with an axe to fell that tree's logs and leaves together.

- Works on every vanilla tree, huge red and brown mushrooms, and crimson and warped huge fungi.
- Trees are told apart by kind: cutting an oak leaves the birch next to it intact.
- Giant spruce and giant jungle trees around 30 blocks tall come down from the base.

![Tree felling](screenshots/tree.gif)

#### 🍃 Leaf clearing

Hit leaves with a hoe or shears to clear the connected leaves of the same tree.

#### 🌿 Mangrove roots

Hit a root with an axe: if it connects to the trunk, the whole tree comes down; otherwise just the roots are cleared.

#### 🛡️ Tools are kept safe

While bulk mining, durability stops at 1 and you get a warning and a sound.

![The durability warning](screenshots/durability-warning.gif)

---

### 📦 Installation

- Available for **Fabric, NeoForge and Forge**, Minecraft 1.20 to 26.3. Pick the file for your loader and Minecraft version: each file works on the version, or the range of versions, in its name (for example `bulkmine-1.5.0+neoforge-1.21.5.jar`, or `bulkmine-1.5.0+fabric-1.21.6-1.21.8.jar` for 1.21.6 to 1.21.8).
- On Fabric, **Fabric API** is required too.
- On NeoForge 1.20.1, use the Forge 1.20.1 file.
- Not available: Forge 1.20.2–1.20.4, and NeoForge 1.20.2 / 1.20.3 / 1.20.5 (short-lived beta releases).
- **On a multiplayer server, the server needs it too**, for the same loader as the clients. With the mod on the client only, the readout shows "Unsupported" and nothing happens. In single player there is nothing to worry about.

---

### ⚙️ For fine-tuning

Everything above is done from the dial. For finer settings there are also a config file and commands.

- `config/bulkmine.json`: size steps, durability cost, felling range, the block lists, and more.
- `/bulkmine config`: your own settings, including cube sizes other than 3 and 5 (`/bulkmine config size 7`).
- `/bulkmine tool` / `/bulkmine block` (operators): register tools from other mods, edit the block lists, the blacklist. Write `hand` for what you are holding, e.g. `/bulkmine tool add hand all`.

---

## BulkMine（日本語）

石や土をまとめて掘り、木を丸ごと伐採する一括破壊Modです。

![設定ダイヤル](screenshots/dial.png)

- **`V` を短く押す**と ON(3) → ON(5) → OFF と切り替わります。**`V` を長押し**すると全設定のダイヤルが開きます。
- **状態が常に見える**：画面の隅に「一括ON:3」「一括OFF」が常に表示されるので、うっかりONのまま掘ることがありません。
- **ツールがいきなり壊れない**：一括破壊中は耐久が残り1で止まり、警告と効果音で知らせます。
- **余計なものを壊さない**：ドロップが出ないブロック（石のつるはしでダイヤ鉱石など）は掘らずに残します。隣の別の木や、プレイヤーが設置した葉の飾りも巻き込みません。
- **追加アイテム・レシピなし**：既存のツールの挙動を拡張するだけです。

![V の短押しで OFF・ON:3・ON:5](screenshots/toggle-cycle.png)

---

### 🎛️ 設定ダイヤル

`V` を長押しするとダイヤルが開きます。項目を指して `V` を離すと決定です。右クリックか Esc で閉じます。

項目をクリックすると、ダイヤルを開いたままその場で反映されます。複数の設定を続けて変えられます。

![ダイヤルの操作](screenshots/dial.gif)

| 項目 | 内容 |
|---|---|
| **サイズ** | OFF → 3 → 5（`V` の短押しと同じ） |
| **下掘り** | 叩いた位置より下も掘る・刈る（立方範囲の下の層、木の切り株や根） |
| **同種のみ** | 立方範囲で叩いたブロックと同じものだけを掘り、伐採ではその木自身の葉だけを刈る |
| **スニーク時のみ** | スニーク中だけ一括破壊する |
| **画面表示** | 画面の隅の表示を出す・隠す |
| **ブロック追加** | 手に持ったブロックを、どのツールで一括破壊するか登録する（管理者） |

**ブロック追加**は手に持ったブロックが対象です。指して離すだけで、ゲーム上の適正ツールで登録します。クリックするとダイヤルの横にツール5種（ツルハシ・シャベル・斧・クワ・ハサミ）の一覧が開くので、クリックするたびにその場で反映されます。全て外すと登録解除です。他Modのブロックも同じ操作で追加できます。

![手に持ったブロックのツールを選ぶ](screenshots/dial-add-block.png)

---

### ✨ 壊せるもの

#### ⛏️ 立方範囲の採掘

叩いたブロックを中心に、立方範囲（既定 3×3×2、叩いた位置より下の層を除く）をまとめて掘ります。石や鉱石などはつるはし、土・砂・砂利はシャベル、苔やスカルクはクワで掘れます。

![立方範囲の採掘](screenshots/stone.gif)

#### 🪓 木の一括伐採

斧で原木を叩くと、その木の原木と葉をまとめて伐採します。

- バニラの木すべてと、巨大キノコ（赤・茶）、ネザーの巨大キノコ（真紅・歪んだ）に対応しています。
- 木は種類ごとに区別されます。オークを切っても隣のシラカバは削れません。
- 高さ30前後の巨大トウヒや巨大ジャングルも根元から倒れます。

![木の一括伐採](screenshots/tree.gif)

#### 🍃 葉の一括刈り

クワやハサミで葉を叩くと、つながった同じ木の葉をまとめて刈ります。

#### 🌿 マングローブの根

斧で根を叩くと、幹までつながっていれば木全体を、つながっていなければ根だけを刈ります。

#### 🛡️ ツールを守る

一括破壊中は耐久が残り1で止まり、警告と効果音で知らせます。

![耐久の警告](screenshots/durability-warning.gif)

---

### 📦 導入

- **Fabric・NeoForge・Forge** の Minecraft 1.20〜26.3 に対応しています。ローダーと Minecraft のバージョンに合ったファイルを選んでください。各ファイルは名前にあるバージョン、または範囲のバージョンでだけ動きます（例：`bulkmine-1.5.0+neoforge-1.21.5.jar`、1.21.6〜1.21.8 用の `bulkmine-1.5.0+fabric-1.21.6-1.21.8.jar`）。
- Fabric では **Fabric API も必要**です。
- NeoForge 1.20.1 では、Forge 1.20.1 用のファイルを使ってください。
- 対応していないもの：Forge 1.20.2〜1.20.4、NeoForge 1.20.2 / 1.20.3 / 1.20.5（短期間のベータ版）。
- **マルチプレイではサーバーにも導入が必要です。** クライアントと同じローダー用のものを入れてください。クライアントだけに入れた場合、画面に「非対応」と表示され、機能は動きません。シングルプレイでは気にする必要はありません。

---

### ⚙️ 細かな設定

ここまでの操作はすべてダイヤルでできます。より細かな設定用に、設定ファイルとコマンドもあります。

- `config/bulkmine.json`：サイズの段階、耐久の消費率、伐採の範囲、対象ブロックの一覧など。
- `/bulkmine config`：自分の設定。3・5 以外の立方サイズも指定できます（`/bulkmine config size 7`）。
- `/bulkmine tool` / `/bulkmine block`（管理者）：他Modのツールの登録、対象ブロックの一覧やブラックリストの編集。手に持ったものは `hand` で指定できます（例：`/bulkmine tool add hand all`）。
