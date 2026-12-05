DIMENSIONAL NEXUS - Nexus Blaster  (Minecraft Java 1.20.1, Forge 47.3.0, Java 17)
===============================================================

KULLANIM
  Sag tik ............ mor portal
  Sol tik ............ pembe portal (Shift + sag tik de calisir)
  V tusu (elde) ...... Overdrive ac/kapat
  B tusu ............. Aktif portallarini kapat
  R tusu (elde) ...... Silahi kendine yaklastirip ust panele bak: panelde "Overdrive" ve "Portallari Kapat"
                       dugmelerine fareyle tikla (R veya Esc ile kapanir). Ayri pencere yok, dugmeler silahin uzerinde.
  (iki tus da Ayarlar > Kontroller > "Dimensional Nexus" altindan degistirilebilir)
  Yaratici envanter .. "Dimensional Nexus" sekmesi
  Tarif .............. lapis, ender incisi, turuncu boya, 3 demir, kizil tas (LEO / III / _R_)

OVERDRIVE (gercek oyun etkisi)
  - Atis bekleme suresi 6 tick -> 2 tick
  - Menzil 64 -> 128 blok
  - Overdrive ile acilan portaldan cikinca 1.5x firlatma hizi
  - Daha yogun parcacik, daha hizli halkalar, pembe enerji rengi, ekranda "OVERDRIVE"

DERLEME
  Yol A - GitHub (bilgisayarda Java gerekmez):
    1) Bos bir GitHub deposu ac, bu klasorun icindekileri (".github" dahil) yukle.
    2) Actions sekmesi > "Build mod" bitince > Artifacts > portalgun-jar'i indir (icinde .jar var).
  Yol B - Kendi bilgisayarinda (JDK 17 + internet):
    Linux/Mac:  sh gradlew build   (Gradle 8.10.2)        Windows:  gradlew.bat build
    (gradlew, eksik olan gradle-wrapper.jar'i resmi Gradle deposundan kendisi indirir)
    Cikti: build/libs/dimensional-nexus-1.0.0.jar  ->  Forge 1.20.1 "mods" klasorune at.

KLASORLER
  reference/                           konsept gorsel
  src/main/java/com/portalgun/         kod (PortalGunRenderer = silah modeli/animasyonlari)
  src/main/resources/assets/portalgun  dokular, sesler (sounds/*.ogg), dil dosyalari

BASARIM: Nexus Blaster uretilince "Nexus Online" basarimi verilir (Dimensional Nexus sekmesi).
DIL: Ingilizce ve Turkce (en_us.json, tr_tr.json). Mod adi Turkce'de de "Dimensional Nexus" kalir.

IKI ELLE TUTUS: 3. sahista iki kol silaha uzanir (geri tepme ve yuruyus salinimi dahil); 1. sahista iki el skininle cizilir.
PORTAL YUZEYI: tavan, zemin ve duvarda tam (1x1x1) bloklar; SlabBlock (yarim blok) haric.

ATIS: kisa geri tepme + namlu kalkisi, parcaciklar namlu ucundan ileri firlar.
NOT: Panel dugmeleri calismazsa V (Overdrive) ve B (Portallari kapat) tuslari her zaman calisir.
Klasor adi "Dimensional Nexus"tur; Gradle yolda bosluk sevmezse klasoru gecici olarak "Dimensional-Nexus" yap.

R EKRANI: Panel tiklama alanlari hesaplanamazsa ekranin altinda iki yedek dugme (Overdrive / Portallari Kapat) gorunur.
Sorun giderme: R ekranindayken Shift basili tut, sol ustte "anim=... rects=..." teshis satiri cikar.

PANEL TUSU: Tusu basili tutmak paneli ac-kapa dongusune sokmaz; hotbar rakamiyla (1-9) ayni tusu kullansan bile silahi o tusla secmek paneli acmaz.
Kapatma: Esc, panel tusu veya envanter tusu.

PANEL: Durum (HAZIR / SARJ OLUYOR / PORTALLAR AKTIF), mor ve pembe portal durumu, aktif portal sayisi, Overdrive ac/kapat, Portallari kapat ve Ekrani kapat dugmeleri panelin uzerinde.
Portal durumu sunucudan paketle gelir (portal acilinca / kapaninca / giris yapinca), panel hic tahmin yurutmez. Panel acikken ates, blok kirma ve etkilesim engellenir.

PORTAL GORUNUMU: tek girdap dokusu surekli doner (kare atlamasi yok); 3 katman farkli hiz/yonde doner, ic katmanlar kameraya gore kayar (tunel/derinlik hissi), iki ters donen enerji halkasi + isik halesi. Acilis (iris + parlama), aktif (nabiz) ve kapanis (donus hizlanir, kuculur, 6 tik) ayni egriyi kullanir. Parcaciklar istemcide uretilir (ag trafigi yok).
Panel: R ekraninda yedek dugmeler kaldirildi, yalnizca silahin ustundeki panel dugmeleri kaldi.

PORTAL (v3): kendi shader'imiz (shaders/core/portal_vortex.*) ile tamamen prosedurel girdap: iki derinlik katmani + paralaks, kara delik ve akrasyon halkasi, akan enerji damarlari, yildizlar, akan enerji halkasi, isik halesi; acilis/aktif/kapanis ayni egride. Shader yuklenemezse (logda "Portal girdabi shader'i yuklenemedi" yazar) eski dokulu portal otomatik devreye girer.

NEXUS SWORD (v4)
  Tarif: 4 ametist kuresi + ender incisi + netherite kulcesi + aglayan obsidyen (AEA / ANA / _O_) -> Nexus Sword
  Sol tik: normal saldiri (mor isik izi, vurus parcaciklari ve sesi)
  Sag tik: Nexus Dalgasi (ileri giden mor hilal, sunucuda hasar verir, bekleme suresi var)
  Ayarlar: config/dimensional-nexus-common.toml  (waveDamage, waveCooldownTicks, waveRange, waveWidth, waveKnockback)
  Yakin dovus hasari/dayaniklilik: src/main/java/com/portalgun/NexusTier.java
  Model: PortalGunRenderer gibi kodla cizilen 3D model (NexusSwordRenderer.java); Blockbench dosyasi yok.
  Sesler: assets/portalgun/sounds/nexus_*.ogg (sentezlenmis, ozel)
