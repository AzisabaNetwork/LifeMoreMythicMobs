# fishingBuff
## Description
対象のプレイヤーに、時間つきの「釣りバフ」を付ける。付いている間、釣りの数字（待ち・寄り・巻ける猶予・大漁・経験値）が変わる。
項目の意味は [LMMMFishing](lmmmFishing.md) と同じ。同じ名前を付け直すと、効果時間と回数が戻り「後から付いた」扱いになる。
`removeCustomAura{n=...}` で外せる。付いているかは条件 `hasFishBuff{n=...}` で見られる。

## Attributes
| Attribute | Aliases | Description | Default |
|:--|:--|:--|:--|
| auraName | aura, n | バフの名前 | fish_buff |
| duration | d | 効果時間(tick) | 200 |
| mode | m | `set`（数字で決める）／`mul`（倍率をかける） | set |
| priority | p | set のバフが重なったとき、大きい方を使う | 0 |
| uses | u | 釣れた回数で切れる（0 なら回数では切れない） | 0 |
| bar | | 残り時間をアクションバーに出す | false |
| onStart | oS | 付いたときのスキル | |
| onEnd | oE | 時間か回数で切れたときのスキル（removeCustomAura で外したときは動かない） | |
| wait | w | 待ち。set は `1to20`、mul は `0.5` | |
| approach | ap | 寄り | |
| bite | biteWindow, bw | 巻ける猶予 | |
| extra | extraCatch, ex | 大漁で足す数（mul でも足し算） | |
| extraChance | ec | 大漁の確率 | |
| exp | expMultiplier, em | 経験値の倍率 | |
| lure | | `ignore`／`vanilla` | |
| weather | | `ignore`／`vanilla` | |

## 重なり方
投げるたびに、この順で決める。
1. 浮きの今の値（Paper の既定。mcMMO の Master Angler が入れた値も含む）
2. 竿の `LMMMFishing` で上書き
3. set のバフで上書き（priority の小さい順・同じなら付いた順に重ねるので、priority が大きい方・後から付いた方が残る。書いていない項目は下の段のまま）
4. mul のバフを掛け算（onFishAura の `wm`・`em` もここに入る）
5. 1〜72000 tick に収める

大漁の数は全部の足し算、確率は一番高い値、経験値の倍率は全部の掛け算。

例: 竿 Wait 60to120 → 「入れ食い」（set, wait=1to20）で 1to20 → 「潮時」（mul, wait=0.5）も付けると 1to10。

## Examples
```yml
# 食べると 1 分間 入れ食い（バーで残り時間を出す）
入れ食いの餌:
  Skills:
  - fishingBuff{n=入れ食い;d=1200;wait=1to20;approach=5to15;bite=40to60;bar=true} @self

# 次の 5 匹は 30% で 1〜2 匹多く釣れる
大漁祈願:
  Skills:
  - fishingBuff{n=大漁;d=6000;uses=5;extra=1to2;extraChance=0.3;oE=大漁おわり} @self

# 待ちと寄りが半分
潮時:
  Skills:
  - fishingBuff{n=潮時;d=200;mode=mul;wait=0.5;approach=0.5} @self

# 入れ食い中だけ光る
入れ食いの光:
  Skills:
  - particle{p=glow;a=5} @self ?hasFishBuff{n=入れ食い}
```

## Aliases
- lmFishBuff
