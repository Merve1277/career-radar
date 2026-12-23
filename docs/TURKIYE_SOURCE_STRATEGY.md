# Türkiye için ilan kaynağı seçimi

**23 Aralık 2026** · M5.2 · Aşağıdaki her satırın inceleme tarihi aynıdır. [Önceki araştırma](ALTERNATIVE_JOB_SOURCES.md), [kaynak envanteri](JOB_SOURCES.md) ve [izin planı](SOURCE_INTEGRATION_PLAN.md) temel alındı. Bu belge entegrasyon izni vermez. Kaynak kaydı, program tanıtımı ve başvuruya açık pozisyon farklı şeylerdir.

## M5.3 için üç görüşme

Sıralama ölçütleri Türkiye ve ilk iş kapsamı, yazılı izin alma yolu, maliyet ve güncelliği doğrulama olanağıdır. İzin zorunlu eşiktir. Aşağıdaki üç adayın hiçbiri bugün otomatik yayına hazır değil. Güvenilirlik değerlendirmesi yayın biçimine dayanır, çalışma süresi ölçülmedi.

|Sıra|İlk talep|Seçim gerekçesi ve durma koşulu|
|---|---|---|
|1 · OBSS|İK ve ilan sahibinden Ankara veya Türkiye uzaktan Java/.NET başlangıç rolleri için imzalı CSV/JSON dışa aktarımı, kapanış ve düzeltme örneği iste.|Tek işverenle kapsam ve silme süresi sınırlandırılabilir. Ankara ofisi rolün konumunu kanıtlamaz. Sadece program sayfası verilirse aktarma yapma.|
|2 · Yerel Yönetimler Genel Müdürlüğü|Duyuru biriminden belediye kadroları için resmî akış, değişiklik bülteni ve eklerdeki kadro satırlarının yeniden kullanım iznini iste.|Çok belediyeye tek kanal. Resmî duyuru güvenilir ancak PDF şemaları değişiyor. Ek lisansı yoksa yalnızca izinli üst veriyi değerlendir.|
|3 · Kuveyt Türk Teknokampüs|Yetenek kazanımı ekibinden dönem, şehir, sınıf ve son tarih içeren izinli program akışı iste.|Öğrenciler için doğrudan BT hedefi. Dönemsel ilanlar sürekli hacim sağlamaz. Yeni dönem ve başvuru bağlantısı doğrulanmadan bildirim üretme.|

Önce ücretsiz pilot iste. İlk 10 iş gününde yanıt alınamazsa izin varsayma. OBSS yerine Softtech, kamu için doğrudan bir belediye, banka için Garanti BBVA ile aynı kapsamı değerlendir. Bunlar öneridir, ileti gönderilmedi. İşverenin kullandığı ATS bilinmiyor. Yalnızca işveren doğrularsa aşağıdaki dağıtım kanallarını seç.

## Kanıt ve izin matrisi

Tablolardaki kodlar her satırın erişim, maliyet, kota ve haklarını tamamlar. **?** incelenen belgelerde doğrulanmadı, işlev kapalı kalır. **Koşullu** yalnız açıklanan kapsamı ifade eder. Adayın başvuru hesabı veri aktarım yetkisi sağlamaz. İndeks işareti resmî alan adındaki arama özetine dayanır, doğrudan belge teyidi gerekir.

|Kod|Kimlik, ücret, sınır|Otomatik alma|Saklama|Gösterim|Eşleştirme|Bildirim|
|---|---|---|---|---|---|---|
|K|Herkese açık tanıtım veya belge. Haricî API kimliği, lisans ücreti ve kota ?|?|?|?|?|?|
|T|Pano ortaklığı, anahtar ve pano kimliği. Always included XML ücretsiz, kota ?|İşveren etkinleştirirse|?|Etkin pano kapsamında|?|?|
|R|İşverenin oluşturup ilettiği XML adresi, ek kimlik, bedel ve kota ?|Belirlenen pano için koşullu|?|Dağıtım kapsamında|?|?|
|H|Anahtarsız ortak kota veya ücretsiz anahtar ile 60/dk ve 10.000/UTC gün|Evet|Kalıcı ?|Atıf ve başvuru bağlantısıyla|?|?|
|M|Anahtarsız ücretsiz, öneri günde 4, dakikada 2 üstü engellenebilir|Evet|?|Atıf ve bağlantıyla|?|?|
|W|Açık RSS, anahtar yok, kota ve ticari bedel ?|RSS kapsamında|?|Atıf ve bağlantıyla|?|?|
|C|Siteye özel Basic anahtar, kayıtlı IP, ücretsiz gelir paylaşımı, 1–100/sayfa, zaman kotası ?|Kullanıcı araması|Bağımsız indeks yasak|Yayıncı kurallarıyla|Katalog için uygun değil|?|
|L|Teklif ve lisans gerekir, kimlik ve kota sözleşmeye bağlı|Lisans gerekir|?|?|?|?|
|D|Anahtar, aylık 345 USD'den, anonim yaklaşık 10/saat, anahtarla 10/sn ve 2 eşzamanlı|Plan kapsamında|Önbellek önerilir, kalıcı ?|?|?|?|

### Kamu ve belediyeler

|Kaynak ve kanıt|Kod|Türkiye ve başlangıç düzeyi|Zorluk ve karar|
|---|---|---|---|
|[Kariyer Kapısı](https://kariyerkapisi.gov.tr/isealim) · [SSS](https://kariyerkapisi.gov.tr/sss)|K|Ulusal, ilana göre. Aday e-Devlet ile girer.|Yüksek. Kurumlar arası servis izni iste. Aday oturumunu kullanma.|
|[Resmî Gazete, Sağlık Bilgi Sistemleri](https://www.resmigazete.gov.tr/ilanlar/eskiilanlar/2026/12/20261217-4-4.pdf)|K|Türkiye, 9 bilişim pozisyonu, .NET dahil. Deneyim satır bazında.|Yüksek. İlan eki ile başvuru kanalını ilişkilendir. Personel kapsamlı izinli RSS teyit edilmedi.|
|[ÖSYM KPSS 2026/2 Tablo 3](https://www.osym.gov.tr/kpss-20262-bazi-kamu-kurum-ve-kuruluslarinin-kadro-ve-pozisyonlarina-yerlestirme-yapmak-icin-tercih-kilavuzu-ve-tablolar) · [lisans kodları s.14](https://dokuman.osym.gov.tr/web/2026/12/lisans-mezunlari-cin-nitelik-kodlari-yas7q7-16152004.pdf#page=14)|K|Ulusal, lisans mezunları, deneyim muafiyeti varsayılmaz.|Yüksek. Dönem bazlı kod sözlüğü lisansı iste.|
|[Yerel Yönetimler, İkizdere örneği](https://yerelyonetimler.csb.gov.tr/ikizdere-belediye-baskanligina-ilk-defa-atanmak-uzere-memur-alim-ilani-duyuru-475483)|K|Türkiye, ilk atama|Yüksek. Öncelik 2. İlk atama tek başına yeni mezun kanıtı değil.|
|[Selçuklu Belediyesi, 2025 satır 2](https://cdn0.selcuklu.bel.tr/selcuklu.bel.tr/AnnouncementContent/2025/04/08/6893-Sozlesmeli_Memur_Al%C4%B1m_Ilan%C4%B1.pdf)|K|Konya, üç mühendis kontenjanı, ek şartlı|Orta. Geçmiş doğrulama örneği, açık ilan değil.|
|[Ankara Kariyer Merkezi](https://kariyermerkezi.ankara.bel.tr/) ve [İBB Bölgesel İstihdam Ofisi](https://bio.ibb.istanbul/about-us) · indeks|K|Ankara ve İstanbul, junior sayısı bilinmiyor. Ankara aday üyeliği ücretsiz.|Orta. Aracılık ilanlarını belediyenin kendi memur kadrosu sayma. Her pano için ayrı izin.|
|[İŞKUR kamu rehberi](https://media.iskur.gov.tr/37951/kamu-i-lanlarina-bas-vuru-rehberi-002.pdf) · [istatistik raporu](https://media.iskur.gov.tr/97695/3-ceyrek-sonuc-raporu.pdf)|K|Türkiye, junior ayrımı ilan düzeyinde doğrulanmadı|Yüksek. Toplu istatistik açık pozisyon verisi değildir. İlan düzeyinde lisanslı veri seti iste.|

### Ankara, savunma ve bankalar

|Resmî kanıt|Kod|Türkiye ve ilk iş sinyali|Zorluk ve sonraki adım|
|---|---|---|---|
|[OBSS](https://obss.tech/tr/yeni-mezun/)|K|Bilkent ofisi, bilgisayar/yazılım yeni mezunları|Düşük, izinli dosya pilotu 1|
|[Softtech](https://softtech.com.tr/en/career)|K|Türkiye genç yetenek, şehir belirsiz|Orta, yazılım kadrolarını iste|
|[ODTÜ Teknokent](https://www.odtuteknokent.com.tr/tr/firmalar/staj.php)|K|Ankara stajı, firma bazında|Orta, üye işverenlere davet iletimi iste|
|[Bilkent CYBERPARK](https://www.cyberpark.com.tr/kurumsal/hizmetler-icerik-8) · indeks|K|Ankara, junior kapsamı belirsiz|Orta, firma rehberini ilan sayma|
|[Hacettepe Teknokent](https://www.hacettepeteknokent.com.tr/tr/firma/turk_teknoloji-104)|K|Ankara yazılım firması örneği, junior belirsiz|Orta, firma bazlı onay|
|[Ankara Üniversitesi Teknokent](https://www.ankarateknokent.com/kariyer-portali/hakkinda)|K|Öğrenci kapsamı sınırlı, staj|Yüksek, kapalı ilanları dışarı aktarma|
|[ASELSAN a Yetenek](https://wwwcdn.aselsan.com/api/file/a_Yetenek_SSS.pdf)|K|Türkiye, 3. sınıftan 4'e geçenler|Orta, PDF adresi API izni değildir|
|[HAVELSAN HİT](https://www.havelsan.com/tr/hit-staj-programi)|K|Türkiye staj|Orta, dönem akışı iste|
|[TUSAŞ SKY](https://kariyer.tusas.com/SKY)|K|Türkiye öğrenci programı|Orta, program ve pozisyonu ayır|
|[ROKETSAN](https://kariyer.roketsan.com.tr/)|K|Türkiye genç yetenek|Orta, CV havuzunu dışla|
|[Kuveyt Türk](https://www.kuveytturk.com.tr/hakkimizda/kuveyt-turk-kariyer/ogrenciler-icin-kariyer)|K|Türkiye BT, 3–4. sınıf yarı zamanlı|Orta, pilot 3|
|[Garanti BBVA](https://www.garantibbva.com.tr/yetenek-ve-kultur/yeni-mezunlar)|K|Türkiye yeni mezun, Talent Week|Orta, etkinlikten ayrı rol iste|
|[İş Bankası](https://ik.isbank.com.tr/pozisyon-detayi/bilgi-teknolojileri-teknisyeni-190) · indeks|K|Türkiye BT, junior belirsiz|Orta, teknisyen ve mühendis ayrımı|
|[Akbank](https://kariyer.akbank.com/) · indeks ve [Python eğitimi](https://www.akbankgenclikakademisi.com/akbank-python-bootcamp-yeni-nesil-proje-kampi-global-ai)|K|Türkiye, eğitim var, junior kadro belirsiz|Orta, eğitimi iş ilanı sayma|
|[Ziraat](https://www.ziraatbank.com.tr/tr/bankamiz/insan-kaynaklari/duyurular), [VakıfBank](https://vbassets.vakifbank.com.tr/bankamiz/vb_uzman-yardimcisi_mufettis_giris-sinavi-ilani-2025_agustos_yatay_a3_08.pdf), [Halkbank](https://kariyer.halkbank.com.tr/tr/isimiz-gucumuz-halk/kariyer-yolculugunda-yardimci-bilgiler/kariyerin-senin-tercihin.html) · indeks|K ayrı ayrı|Türkiye, sınavlı giriş yolları, güncel junior BT kadroları teyitsiz|Yüksek, üç bankadan ayrı sınav takvimi ve kadro dağıtım izni iste|

### Dağıtım kanalları ve bağımsız sağlayıcılar

|Kanıt|Kod|Türkiye ve junior|Zorluk ve karar|
|---|---|---|---|
|[Recruitee](https://support.recruitee.com/en/articles/1066240-post-your-jobs-to-job-boards-not-available-in-recruitee)|R|İşverenin seçtiği kadrolar, hacim ?|Düşük. Önce yetkili XML örneği, silme ve yenileme sözleşmesi.|
|[Teamtailor](https://support.teamtailor.com/en/articles/7883983-integrate-your-job-board-with-teamtailor)|T|Etkinleştiren işverene bağlı, junior garantisi yok|Orta. Partner başvurusu ve test ortamı gerekir. Silme olayını ayrıca yapılandır.|
|[Himalayas API](https://himalayas.app/docs/remote-jobs-api) ve [§30A](https://himalayas.app/terms)|H|Türkiye filtresi ve junior uzaktan arama, yerel kamu kapsamı kanıtlanmadı|Düşük. Bağımsız gösterim için ilk yedek. Kaynak ve applicationLink zorunlu. Başka panolara dağıtma, JobPosting işaretlemesi üretme. Kalıcı izleme için teyit bekle.|
|[Remotive](https://github.com/remotive-com/remote-jobs-api)|M|Uzaktan, Türkiye ve junior ilan bazında|Düşük. 24 saat gecikme, üyelik duvarı koyma. Kısa süreli duyuru için zayıf.|
|[We Work Remotely RSS](https://weworkremotely.com/remote-job-rss-feed)|W|Uzaktan, Türkiye ve junior garantisi yok|Düşük. Kaynağa bağlantı ver. Tam arşiv izni varsayma.|
|[Careerjet arama](https://www.careerjet.com.tr/partners/api) ve [şartlar](https://www.careerjet.com/partners/register/as-publisher/terms-and-conditions)|C|Türkiye araması, junior hacmi ?|Yüksek uyumsuzluk. Kullanıcı IP ve tarayıcı bilgisi ister. Bağımsız katalog, rakip hizmet ve yeniden dağıtım kısıtları nedeniyle ele.|
|[Careerjet Jobs Data](https://www.careerjet.com.tr/recruiter/jobs-data-api)|L|İstanbul Java örneği hacim kanıtı değil|Orta. Ayrı ürün. Türkiye örneklemi ve kullanım teklifi olmadan bütçe ayırma.|
|[Jobdata API](https://jobdataapi.com/docs/) ve [fiyat](https://jobdataapi.com/accounts/pricing/)|D|Türkiye ve ilk iş kapsamı ölçülmedi|Orta. Rakip API yasağı ve ücret nedeniyle ertele.|

## Pilot sözleşmesi ve kabul

1. Yetkili kişiden kanal, alanlar, atıf, kota, geçici kopya süresi, kalıcı saklama, gösterim, profil eşleştirmesi, uygulama içi bildirim, düzeltme, iptal ve silme sürelerini ayrı ayrı yazılı al. İzin kaydı ve kullanıcı onayı olmadan ağ erişimi başlatma. Yalnız gösterim izni varsa izleme pilotuna alma.
2. Önce çevrimdışı örneklerle mevcut kaynak kimliği, kilit, kota ve çalışma geçmişini kullan. Kaynak ve dış kimlikle tekilleştir. Başlangıç aktarımı bildirim üretmesin. Sonraki yeni kimlikleri yalnız izinli hesaplara bir kez bildir. Eksik akış kapanış sayılmasın.
3. Onaydan sonra 14 günlük izole deneme önerilir. Yayıncının referans listesiyle günlük karşılaştır. Hedef en az üç ayrı Türkiye'ye uygun teknik fırsat ve bunlardan en az biri staj veya ilk iş. Tekrarlı kayıt, hatalı kapanış, yetkisiz bildirim ve kota ihlali sıfır olmalı. Her kayıtta kaynak, özgün bağlantı ve kontrol zamanı bulunmalı. Düzeltme ve iptali bir sözleşme süresi içinde uygula. Referans yoksa kapsama oranı bildirme. Hacim yetmezse denemeyi yetersiz olarak raporla.

## Kamu ilanı modeli önerisi

Henüz şemaya eklenmedi. İlan bülteni ile kadro satırı bire çok ilişkilidir.

- Bülten için institutionId, institutionName, externalAnnouncementId, revision, officialAnnouncementUrl, applicationUrl, publishedAt ve supersedesId tut. Resmî kurum alan adını ve belgeyi insan doğrulasın. Başvuru portalı, duyurunun kaynağı yerine geçmez.
- Kadro için positionCode, title, city, quota, applicationStart, applicationEnd, datePrecision, rawDeadlineText ve Europe/Istanbul kullan. Gün veya mesai bitimi verilmişse saat uydurma. Sınav ve mülakat tarihlerini ayrı tut. Düzeltmede önceki son tarihi geçersiz kıl.
- Şartları AND/OR grupları ile modelle. educationLevel, acceptedPrograms, qualificationCodes, guideEdition, kpssYear, scoreType, minimumScore, scoreWeight, missingScorePolicy ve ek belgeler ayrı olsun. Her koşulun belge sayfası, satırı ve inceleme durumu bulunsun. Bilinmeyen koşul uygunluk onayı değildir.
- Selçuklu örneğinde 20–23 Mayıs 2025 mesai bitimi, bilgisayar mühendisliği **ve** en az B ehliyet **ve** P3 ≥75 gerekir. ÖSYM 4531 birden fazla program içerir. Bu kodu Selçuklu ilanına kendiliğinden ekleme.
- Sağlık Bakanlığı örneğinde başvuru 17 Aralık 2026–4 Ocak 2027 saat 15.00, kanal Kariyer Kapısı. P3 ağırlığı %70, puan yoksa 70 kabulü taban puan değildir. 20–29 Ocak mülakat takvimidir.
- Aynı kurum, duyuru numarası ve kadro koduyla farklı yayınları ilişkilendir. Kod yoksa benzer başlıkla otomatik birleştirme. Çelişkili tarihlerde bildirimi incelemeye al. Toplu üç kontenjan tek pozisyon kaydıdır.

## Mevcut kaynak

[Jobicy sayfalama ve bütçe](JOBICY_MONITORING.md) ilk sayfaya öncelik verir, yalnızca kota artarsa ikinci sayfayı okur. Sonraki pilotta devam dönen tur oranını, ikinci sayfadaki benzersiz yeni kimlikleri ve ilk sayfaya dönüş gecikmesini ölç. İkinci sayfada da devam varsa kapsam eksik sayılır. Daha derin taramaya geçmeden bütçe ve güncellik hedefini yeniden değerlendir. Jooble ve Himalayas kapalı kalır.
