# TanriBoss (Paper 1.21.11, Java 21)

Derleme:  mvn package   ->  target/TanriBoss.jar  -> sunucunun plugins/ klasorune at.

Komutlar (yetki: tanriboss.admin, varsayilan op):
  /tboss spawn            Boss'u 10 blok onunde uyandirir (intro animasyonu ~5 sn, o sirada olumsuz)
  /tboss kill             Boss'u loot vermeden kaldirir
  /tboss skill <isim>     Skill testi: meteor, shatter, pillar, shockwave, lightning, blackhole, summon

Fazlar: %100-50 Faz 1, %50-25 Faz 2 (yildirim, kara delik, minyon), %25 alti Faz 3 (cok hizli).
Loot: Tanri Kilici (Sharpness 7), 3 Nether Star, 8 Netherite, 4 Enchanted Golden Apple, 8000 XP.
Ayar icin BossManager.java: MAX_HP, dmg(), cooldown() ve skill suredeleri.
