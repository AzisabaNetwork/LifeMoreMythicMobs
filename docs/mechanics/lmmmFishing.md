# LMMMFishing（釣り竿の設定）
## Description
MythicMobs の釣り竿アイテムの設定に `LMMMFishing:` を書くと、その竿で投げたときの釣りの数字が変わる。
書いていない竿はバニラのまま。値は投げるたびに読むので、`/mm reload` で変えた値は次に投げたときから効く。
時間つきで変えたいときは [fishingBuff](fishingBuff.md) を使う。竿とバフは同じ項目名で書ける。

釣りの流れ（Minecraft 1.21.11）:
1. **待ち**（Wait）… 浮きが水に入ってから、魚が寄り始めるまで。バニラは 100〜600 tick
2. **寄り**（Approach）… 泡の線が浮きに寄ってくる時間。バニラは 20〜80 tick
3. **巻ける猶予**（BiteWindow）… 浮きが沈んでから魚が逃げるまで。バニラは 20〜40 tick

## Attributes
| 項目 | 意味 | 書き方 | 既定 |
|:--|:--|:--|:--|
| Wait | 待ち | `30`・`20to60`・`1.5s`・`1sto3s` | 100to600 |
| Approach | 寄り | 同上 | 20to80 |
| BiteWindow | 巻ける猶予 | 同上 | 20to40 |
| ExtraCatch | 大漁: 釣れた物の数に足す数 | `1`・`0to2` | 0 |
| ExtraChance | 大漁が起きる確率 | `0.3` | 1.0 |
| ExpMultiplier | 釣り上げたときの経験値の倍率 | `2` | 1 |
| Lure | ルアーの扱い。`ignore`（無視）／`vanilla`（1 レベルにつき 100 tick 待ちから引く） | | Wait を書いたら ignore |
| Weather | 雨（25% で倍速）・屋根の下（50% で止まる）の影響。`ignore`／`vanilla` | | vanilla |

- 時間は tick。`s` を付けると秒（`1.5s` = 30 tick）。1〜72000 tick に収める。
- 大漁: 重ねられる物は数が増え、重ねられない物は同じ物が同じ速さでもう 1 つ飛んでくる。
- 読めない値は、サーバーのログに 1 回だけ警告して既定の値で動く（小さい方と大きい方が逆なら入れ替えて使う）。
- `Lure` を `ignore` にする理由: ルアー V は 500 tick 引くので、`Wait` を 500 以下にすると待ちがいつも 1 tick になり、書いた数字が効かない。

## Examples
```yml
入れ食いの竿:
  Id: FISHING_ROD
  Display: '&b入れ食いの竿'
  LMMMFishing:
    Wait: 20to60
    Approach: 10to20
    BiteWindow: 40to60
```

## 目安（雨なし・空が見える・開けた水。浮きが水に入るまでの約 0.2〜1 秒は含まない）
| 設定 | かかるまで | 巻ける猶予 |
|:--|:--|:--|
| バニラ（100to600 ＋ 20to80） | 6〜34 秒 | 1〜2 秒 |
| Wait 60to120・Approach 10to30 | 3.5〜7.5 秒 | 1〜2 秒 |
| Wait 1to20・Approach 5to15・BiteWindow 40to60 | 0.3〜1.75 秒 | 2〜3 秒 |

## ほかのプラグインとの関係
- **mcMMO の Master Angler**: 投げた 1 tick 後に待ちを書き換える。LMMM はその後と、浮きが水に入ったときにもう一度入れ直す。
  竿・バフで Wait を書いていれば LMMM の値になり、`mode=mul` のバフだけなら mcMMO で短くなった後の値に倍率がかかる。
- **mcMMO の釣りすぎ防止**（experience.yml の `ExploitFix.Fishing`）: 前に釣ってから 1 秒以内にまた釣る・同じ場所で 10 回釣ると、
  釣れた物を消して経験値を 0 にする。入れ食いでもこれは効く。

## 調整
- `/lmmm fish debug` … 投げるたびに、効いている物と決まった値・水に入った時刻・かかった時刻をチャットに出す（本人だけ）。
- `/lmmm fish buffs [プレイヤー]` … 付いている釣りバフ。
