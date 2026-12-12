# onFishAura
## Description
対象のプレイヤーに Aura を付与し、効果時間中に釣りをすると、場面ごとにスキルを発火する。
同じ `auraName` の Aura を付け直すと、重ならずに効果時間だけ延びる。`removeCustomAura{n=...}` で外せる。

| 場面 | 起きるとき | @trigger |
|:--|:--|:--|
| onCast | 釣り竿を投げた | 本人 |
| onBite | 魚がかかった（浮きが沈んだ） | 本人 |
| onCatch | 魚（アイテム）を釣り上げた | 本人 |
| onHook | Mob・プレイヤーを釣り竿で引っぱった | 引っぱった相手 |
| onFail | かかった魚に逃げられた | 本人 |
| onReel | 何もかからずに巻いた・地面に刺さった浮きを巻いた | 本人 |
| onApproach | 泡の線が浮きに寄り始めた | 本人 |

onCatch では、釣れた物がスキル変数に入る。
- `<skill.var.fish-item>` … MythicMobs のアイテムなら内部名、ほかは素材名（例: `COD`）
- `<skill.var.fish-amount>` … 個数
- `<skill.var.fish-exp>` … もらえる経験値（`expMultiplier` をかけた後）

## Attributes
| Attribute | Aliases | Description | Default |
|:----------|:--------|:------------|:--------|
| auraName | aura, n | オーラの名前 | fish_aura |
| duration | d | オーラの持続時間(tick) | 200 |
| onStart | oS | オーラが付与されたら発火 | |
| onTick | oT | 一定の間隔で発火 | |
| tickInterval | ti | onTick の間隔(tick) | 1 |
| onEnd | oE | 効果時間が切れたら発火（removeCustomAura で外したときは発火しない） | |
| onCast | oCa | 釣り竿を投げたら発火 | |
| onBite | oB | 魚がかかったら発火 | |
| onCatch | oC | 魚を釣り上げたら発火 | |
| onHook | oH | Mob・プレイヤーを引っぱったら発火 | |
| onFail | oF | 魚に逃げられたら発火 | |
| onReel | oR | 何もかからずに巻いたら発火 | |
| onApproach | oAp | 泡の線が寄り始めたら発火 | |
| waitMultiplier | wm | 待ちと寄りの時間の倍率（0.5 で半分）。[fishingBuff](fishingBuff.md) の mode=mul と同じ重なり方 | 1.0 |
| expMultiplier | em | 釣り上げたときの経験値の倍率 | 1.0 |

## Examples
> 1 分間、魚が 2 倍の早さでかかり、釣れた物をチャットに出す
```yml
釣り日和:
  Skills:
  - onFishAura{n=釣り日和;d=1200;wm=0.5;oB=かかった;oC=釣れた} @self

かかった:
  Skills:
  - sound{s=entity.experience_orb.pickup;p=1.6} @self

釣れた:
  Skills:
  - message{m="&b<skill.var.fish-item> &7を &f<skill.var.fish-amount> &7匹釣った！"} @self
```

## Aliases
- onFish
