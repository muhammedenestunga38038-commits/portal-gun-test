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

NEXUS SWORD (v6)
  Tarif: 4 ametist kuresi + ender incisi + netherite kulcesi + aglayan obsidyen (AEA / ANA / _O_) -> Nexus Sword
  Saldiri hasari 11, dayaniklilik 4500, saldiri hizi 1.8 (NexusTier.java)
  Sol tik: normal saldiri + anime tarzi kesis efekti (asagida)
  Sag tik: Nexus Dalgasi (ileri giden mor hilal, sunucuda hasar verir, bekleme suresi var)
  Z: Nexus Slash / Boyutsal Kesik (asagida)
  Ayarlar: config/dimensional-nexus-common.toml
    [nexus_sword]  waveDamage, waveCooldownTicks, waveRange, waveWidth, waveKnockback
    [nexus_slash]  slashDamage (18 = 9 kalp), slashCooldownTicks (200 = 10 sn), slashWindupTicks, slashRange,
                   slashWidth, slashKnockback, slashImpactRadius
    Not: bu dosya ilk calistirmada olusur; sonradan degisen varsayilanlar var olan dosyaya islemez.
    Cooldown 10 saniye degilse dosyayi silin ya da slashCooldownTicks degerini 200 yapin.
  MODEL: siyah / koyu mor, parlak mor damarli, tirtikli anime kilici. Ortada buyuk kristal, yildiz biciminde
    koruyucu (kanat ve boynuzlar), halkali kabza, sivri topuz, kilicin etrafinda donen mor halkalar ve suzulen
    kristal kiymiklari. Model verisi NexusSwordModel.java (yuz listesi), cizim NexusSwordRenderer.java,
    renkler nexus_sword_palette.png (16 hucre). Blockbench dosyasi yok; model kodla cizilir.
    Elde boyut/konum: assets/portalgun/models/item/nexus_sword.json icindeki "display" (scale, translation,
    rotation). 1. sahista kilic cok buyuk/kucuk gorunuyorsa firstperson_righthand scale degerini degistirin.
  SOL TIK EFEKTLERI (NexusStrikeFx.java): partikul yok; ozel cizilen enerji seritleri, kristal parcalar ve
    parlamalar. Her savurusta bir oncekinden farkli bir tur secilir:
      1) Circular Slash: hedefi saran buyuk kavisli mor-beyaz enerji yayi, ic kenarinda sivri parcalar
      2) Cross Slash: capraz iki enerji kesigi, kesisimde beyaz-mor parlama ve etrafa saçilan koyu parcalar
      3) Energy Ring: hedefin cevresinde genisleyen iki halka, sivri parcalar, yukselen isik sutunlari
    Efektler yalnizca gorsel (hasar vanilla saldiri yolundan, degismedi); hedef yoksa bakilan noktada cikar.
    Z ve sag tik savurmalari bu efekti tetiklemez. Kisa omurlu (10-14 tik) ve en fazla 12 efekt eszamanli.
    Vanilla "supurme" (beyaz yay) kilicin supurme saldirisi aktifken ayrica cikabilir; istenirse kapatilir.
  Sesler: assets/portalgun/sounds/nexus_*.ogg (sentezlenmis, ozel)

NEXUS SLASH (Z) VE HUD
  Z tusuna basinca kilic enerji toplar (yukleme animasyonu), kisa sure sonra savurur ve kavisli bir enerji kesigi
  ileri gider. Bir yuzeye veya varliga carpinca gerceklik catlaklari ve enerji halkasi cikar.
  Hasar, bekleme suresi ve carpisma SUNUCUDA hesaplanir; efektler yalnizca gorsel. HUD'daki bekleme sayaci
  sunucudan gelen gercek sureyi gosterir. Bekleme bitmeden tekrar basilirsa sunucu istegi reddeder.
  Tuslar: Z, C, X, V (Ayarlar > Kontroller > "Dimensional Nexus"; yalnizca kilic elindeyken calisir,
  baska tusla cakisirsa Minecraft cakisma uyarisi verir). Su an yalnizca Z aktif; C, X, V gorunur ama kilitli.
  HUD yalnizca Nexus Sword ana eldeyken cizilir: sol ustte baslik, sag ustte durum paneli, ust ortada yetenek
  afisi (yetenek kullanilinca), sol altta bildirim, alt ortada 4 yetenek paneli ve iki yaninda can/zirh/aclik
  cubuklari. Bu sirada vanilla kalp/zirh/aclik ve efekt simgeleri gizlenir; yaratici modda can/zirh/aclik
  gizli kalir, yetenek paneli gorunur. Tus etiketleri Kontroller'deki atamaya gore guncellenir.
  Kod: NexusAbilities (sunucu), NexusSlashEntity / NexusSlashRenderer, SwordState + ClientSwordPose (animasyon),
  NexusHud + HudState (arayuz), shaders/core/nexus_slash.* (shader yuklenemezse dokulu yedek devreye girer).
  Ag protokolu surumu 5 (eski surumle ayni sunucuya baglanilamaz).
