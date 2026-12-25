# Antreman Takip

Haftalık antrenman programı için kişisel, süresiz kilo/tekrar takip uygulaması (Android, Kotlin + Jetpack Compose).

**İndir:** https://github.com/akema01/kilo-takip/releases/latest/download/KiloTakip.apk

- 4 antrenman (A–D), güne bağlı değil; haftada 4 antrenman hedefi (Pzt–Paz).
- Set set kayıt: programın önerdiği set/tekrar sabit durur, yapılan kilo ve tekrar ayrıca girilir. Yapılmayan hareket ya da kardiyo "Yapmadım" diye işaretlenir. Fark (ör. "+1 tekrar") görünür.
- Bütün setler aynı kiloyla üst tekrar sınırına ulaşınca "Kiloyu artır" uyarısı.
- Isınma seti önerisi, set başına kalan tekrar (RIR) kaydı ve 3 antrenman ilerleme olmayınca kilo düşürme önerisi.
- Geçen haftanın özeti, kas grubu başına haftalık set; seri ve ölçü hatırlatmaları, protein kısayolları.
- Antrenman serisi: biten her antrenman seriyi bir artırır, 4 antrenman tutmadan biten hafta sıfırlar. Alevin rengi seriyle değişir.
- Haftanın yolu: her antrenman bir kristal kazandırır ve Zümrüt Han'ın canından bir parça götürür; her kristal Han'ın tacında bir taş yakar, dördüncüde taç Alaz'ın olur.
- Piksel art görünüm: Alaz'ın şehri ve Zümrüt Han'ın kalesi (özgün karakterler). Resimler ve yazı tipi `node tools/art.js` ile üretilir.
- Günlük protein hedefi (elle girilmezse kilonun 2 katı gram) ve kreatin takibi; istenirse her gün seçilen saatte bildirim.
- Kilo ve bel hedefi boydan hesaplanır (BMI 24, bel/boy 0.47).
- Takip'te piksel şehir: her hafta bir bina, her antrenman bir kat.
- Ana ekran widget'ı: seri, haftanın kristalleri ve sıradaki antrenmanı başlatma (menü → Widget'ı ana ekrana ekle).
- Aynı hareket farklı günlerde geçmişi paylaşır (ör. Lateral Raise Pzt + Cuma).
- Menü → Yedek dosyası kaydet / aç.

Testler (arayüz dahil, emülatör gerekmez): `gradle testDebugUnitTest`; ekran görüntüleri `app/build/shots` altına yazılır.

`main`'e her push GitHub Actions ile imzalı APK derler ve yeni bir release yayınlar.
