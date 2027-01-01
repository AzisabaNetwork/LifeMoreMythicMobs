# setDamageModifierAura
## Description
対象が**与える**ダメージに、一定時間だけ倍率を掛けるオーラを付与する。

- 名前の違うオーラどうしは、倍率が**掛け算**で重なる(1.1倍と1.2倍なら1.32倍)。同じ名前は上書き(時間も付け直し)
- `type` を書かなければ、直接攻撃・飛び道具・スキルダメージのすべてに効く
- 防具で減る前のダメージに掛かる
- 効かないもの
  - 自分自身へのダメージ(スキルの代償など)
  - 棘の鎧の反射
  - 0以下のダメージ(マイナスのダメージによる回復)
  - 攻撃者が本人でも本人の飛び道具でもないダメージ(TNT、毒、炎上など)
- ほかのプラグインが攻撃者を指定して与えるダメージは、直接攻撃(MELEE)として扱う
- 与えたダメージの量を元にした追加ダメージ(`<skill.var.damage-amount>` を使うもの)は、元の一撃と追加ダメージの両方に倍率が掛かる
- MythicMobs の aura とは別の仕組み
  - `hasaura` では調べられず、`auraremove` でも消えない
  - 死亡・ログアウトでは消えないが、時間が来れば切れる(サーバーをまたがない。再起動で消える)
  - 時間は実時間で数える(1tick = 0.05秒。サーバーが重くても延びない)
## Attributes
| Attribute | Aliases | Description | Default |
|:--|:--|:--|:--|
| auraName | | オーラの識別名 | default |
| multiplier | m | ダメージの倍率(`1.1` で1割増し、`0.9` で1割減)。掛け合わせた結果が0未満なら0として扱う | 1.0 |
| duration | d | 持続時間(tick) | 100 |
| type | | 対象にするダメージ。`,` 区切りで複数可(下の表)。プレースホルダーは使えない | ALL |

### type
| 値 | 対象 |
|:--|:--|
| MELEE | 本人が直接殴ったダメージ |
| PROJECTILE | 本人が撃った飛び道具(弓・クロスボウ・トライデントなど) |
| SKILL | MythicMobs のスキルダメージ(`damage` `tDamage` `mobTDamage` など。スキルの projectile / missile の弾も含む) |
| ALL | 全部 |

表にない名前を書くと、読み込み時にコンソールへ警告を出し、その名前の分は効かない(正しい名前が1つもなければ何にも効かない)。
## Examples
> 15秒間、与えるダメージすべてを1.1倍にする
```yml
Example:
 Skills:
 - setDamageModifierAura{auraName=example;d=300;m=1.1} @self
```
> 直接攻撃とスキルだけを1.2倍にする
```yml
Example:
 Skills:
 - setDamageModifierAura{auraName=example;d=300;m=1.2;type=MELEE,SKILL} @self
```
