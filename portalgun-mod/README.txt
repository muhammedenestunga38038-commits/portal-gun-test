Portal Gun (Forge 1.20.1)
1) JDK 17 kur.
2) Forge 1.20.1 MDK'yi indir, icindeki "gradlew", "gradlew.bat" ve "gradle" klasorunu bu klasore kopyala.
3) Bu klasorde:  gradlew build
4) Jar: build/libs/portalgun-1.0.0.jar  -> mods klasorune at (Forge 1.20.1).
Kullanim: Sag tik = mor portal, Sol tik (veya Shift + sag tik) = pembe portal.

GitHub ile derleme (bilgisayarda Java kurmadan):
1) github.com'da ucretsiz hesap ac, yeni bir bos repo olustur.
2) Bu klasorun icindekileri (".github" klasoru dahil) repoya yukle.
3) Repo > Actions sekmesi > "Build mod" calismasi bitince > Artifacts > portalgun-jar'i indir (zip icinde jar var).

Portal Gun 2.0: reference/portal_gun_2_concept.png konsept gorseli. Silah 3D modeli:
assets/portalgun/models/item/portal_gun.json (Blockbench ile acilip duzenlenebilir; elde duruslari "Display" sekmesinden ayarlanir).
