# Resmi kurum bağlantıları · 20 Aralık 2026

[Kaynak araştırmasının](JOB_SOURCES.md) beş kurum kategorisindeki 42 bağlantı kontrol edildi. Bunlar rehberdeki 26 hedefi, kariyer kanalı doğrulanmamış iki kurum sitesini ve 14 ek kanıtı kapsar. ATS ve iş arama API uçlarına istek yapılmadı. HTTPS sertifika kontrolü açık tutuldu. HEAD, gerektiğinde gövdesi kaydedilmeyen GET ve en fazla altı HTTPS yönlendirmesi kullanıldı. İlanlar çıkarılmadı. Kodlar bu ortamda görülen yanıtlardır. 200 sonucu ilan veya kullanım izni olduğunu göstermez.

33 adres 200, ikisi 204 döndürdü. Bir 403, bir 404 ve beş bağlantı hatası alındı. Halkbank başvuru bağlantısı aynı resmi alan adındaki giriş sayfasına yönlendi.

## Yeniden kontrol gerektiren adresler

- Halkbank ve Türk Telekom kariyer portallarının sertifika zinciri yerelde doğrulanamadı (curl 60). Albaraka Türk sayfası 204 döndürdü. Bu üç hedefin kullanıcıya görünen içeriği teyit edilemedi.
- İş Bankası ve TUSAŞ için aktarım hatası (curl 56), HAVELSAN alım süreci için TLS hatası (curl 35), Hepsiburada için 403 görüldü. ROKETSAN 204 döndürdü. İkinci web kontrolünde bu beş resmi sayfa için sayfa başlığı ve içerik erişilebildi. Yerel erişim farkı devam ediyor.
- Yerel Yönetimler örnek duyurusu 404 döndürdü. Rehberde bağlantısı verilen kurum ana sayfası 200 döndürdü. Geçmiş duyurunun yerine başka bir duyuru eklenmedi.
- Hacettepe ve Malatya Teknokent kurum sitelerine erişilebilmesi kariyer kanalını doğrulamaz. İki kayıt da bağlantısız kaldı. Geçici hatalar yüzünden kayıtlar silinmedi veya başka alan adlarına taşınmadı.

## Adres bazında sonuçlar

| Belgelenen bağlantı | Yerel sonuç | Son hedef |
|---|---|---|
| [Akbank](https://kariyer.akbank.com/shared/advert-list) | 200 | Aynı adres |
| [İş Bankası](https://www.isbank.com.tr/bankamizi-taniyin/iste-kariyer) | curl 56 | Bağlantı kurulamadı |
| [Ziraat Bankası](https://www.ziraatbank.com.tr/tr/bankamiz/insan-kaynaklari/duyurular) | 200 | Aynı adres |
| [Garanti BBVA](https://kariyer.garantibbva.com.tr/) | 200 | Aynı adres |
| [SSS](https://kariyer.garantibbva.com.tr/sikca-sorulan-sorular) | 200 | Aynı adres |
| [VakıfBank](https://www.vakifbank.com.tr/tr/bankamiz/hakkimizda/insan-kaynaklari/kariyer/bankacilik-ilanlari) | 200 | Aynı adres |
| [Halkbank](https://kariyer.halkbank.com.tr/) | curl 60 | Bağlantı kurulamadı |
| [Başvuru](https://basvuru.halkbank.com.tr/) | 200 | https://basvuru.halkbank.com.tr/kariyerbasvuru/giris |
| [Albaraka Türk](https://albaraka.hrpeak.com/) | 204 | Aynı adres |
| [ASELSAN](https://www.aselsan.com/tr/kariyer) | 200 | Aynı adres |
| [HAVELSAN](https://kariyer.havelsan.com.tr/) | 200 | Aynı adres |
| [Alım süreci](https://www.havelsan.com/tr/alim-sureci) | curl 35 | Bağlantı kurulamadı |
| [ROKETSAN](https://kariyer.roketsan.com.tr/) | 204 | Aynı adres |
| [TUSAŞ](https://kariyer.tusas.com/) | curl 56 | Bağlantı kurulamadı |
| [STM](https://www.stm.com.tr/tr/merak-ettikleriniz) | 200 | Aynı adres |
| [Turkcell](https://kariyerim.turkcell.com.tr/genc-yetenek) | 200 | Aynı adres |
| [Türk Telekom](https://turktelekomkariyer.com.tr/) | curl 60 | Bağlantı kurulamadı |
| [Resmi portal açıklaması](https://medya.turktelekom.com.tr/turk-telekom-da-ise-alimlar-tamamen-dijital/) | 200 | Aynı adres |
| [Genç mühendis programı](https://medya.turktelekom.com.tr/turk-telekom-gelecegi-genclerle-birlikte-insa-ediyor/) | 200 | Aynı adres |
| [Trendyol](https://careers.trendyol.com/join-us) | 200 | Aynı adres |
| [Hepsiburada](https://kurumsal.hepsiburada.com/tr/hakkimizda/kariyer) | 403 | Aynı adres |
| [Canonical](https://canonical.com/careers) | 200 | Aynı adres |
| [Arama](https://canonical.com/careers/results) | 200 | Aynı adres |
| [Insider One](https://insiderone.com/open-positions/) | 200 | Aynı adres |
| [Lever ilan panosu](https://jobs.lever.co/insiderone/) | 200 | Aynı adres |
| [OBSS](https://obss.tech/en/new-graduates/) | 200 | Aynı adres |
| [CodeCamp](https://obss.tech/en/codecamp/) | 200 | Aynı adres |
| [ODTÜ Teknokent ATOM](https://www.atom.org.tr.odtuteknokent.com.tr/) | 200 | Aynı adres |
| [Bilkent Cyberpark](https://www.cyberpark.com.tr/kurumsal/hizmetler-icerik-8) | 200 | Aynı adres |
| [Üniversite kanıtı](https://w3.bilkent.edu.tr/web/kalite_guvencesi/kidr_kanitlari/2026/C/%5B5%5DC.1.1.3.Cyberpark.pdf) | 200 | Aynı adres |
| [Hacettepe Teknokent](https://hacettepeteknokent.com.tr/tr) | 200 | Aynı adres |
| [Ankara Teknokent](https://www.ankarateknokent.com/kariyer-portali/hakkinda) | 200 | Aynı adres |
| [Malatya Teknokent](https://malatyateknokent.com.tr/malatya-teknokent/hakkimizda) | 200 | Aynı adres |
| [Kariyer Kapısı](https://kariyerkapisi.gov.tr/isealim) | 200 | Aynı adres |
| [ÖSYM](https://osym.gov.tr/) | 200 | Aynı adres |
| [KPSS kılavuzu](https://osym.gov.tr/kpss-20262-bazi-kamu-kurum-ve-kuruluslarinin-kadro-ve-pozisyonlarina-yerlestirme-yapmak-icin-tercih-kilavuzu-ve-tablolar) | 200 | Aynı adres |
| [AİS](https://ais.osym.gov.tr/) | 200 | Aynı adres |
| [Yerel Yönetimler Genel Müdürlüğü](https://yerelyonetimler.csb.gov.tr/) | 200 | Aynı adres |
| [Örnek duyuru](https://yerelyonetimler.csb.gov.tr/aydin-buyuksehir-belediye-baskanligina-ilk-defa-atanmak-uzere-memur-alim-ilani-duyuru-472407) | 404 | Aynı adres |
| [İŞKUR](https://www.iskur.gov.tr/) | 200 | Aynı adres |
| [İş arayan kılavuzu](https://statik.iskur.gov.tr/docs/iskur.kullanim.kilavuzu.isarayan.pdf) | 200 | Aynı adres |
| [e-Şube](https://esube.iskur.gov.tr/) | 200 | Aynı adres |
