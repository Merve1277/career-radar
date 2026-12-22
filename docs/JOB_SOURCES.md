# İş ilanı kaynak araştırması

> **22 Aralık 2026 · M5.0** — [Güncel izin matrisi ve pilot sınırları](LIVE_SOURCE_READINESS.md) aşağıdaki erken planların önündedir. Canlı istek yetkisi yoktur. İlk pilot için öneri, ayrı onaydan sonra toplam en fazla üç çağrıdır. İki haftalık ölçüm sonraki bir değerlendirmedir.

Araştırma tarihi: 19 Aralık 2026. Kapsam: Türkiye'deki öğrenciler, yeni mezunlar ve junior teknoloji çalışanları. Resmi web sayfaları ve sağlayıcı belgeleri incelendi. API çağrısı ya da oturum gerektiren işlemler denenmedi. Tarih tüm satırlar için geçerlidir; doğrulama, bağlantı ve belge kanıtının incelenmesini ifade eder.

[20 Aralık 2026 erişim kontrolü](SOURCE_VERIFICATION.md) kurum bağlantılarının son durumunu ve sonuçlandırılamayan kontrolleri içerir. Erişim izni ve yeniden yayın koşulları değişmedi.

## Değerlendirme yöntemi

- **verified**: Teknik sözleşme, erişim ve CareerRadar için kullanım/yeniden yayın izni doğrulanmış.
- **permission required**: Teknik yöntem belgelenmiş veya iş birliğiyle mümkün olabilir; izin alınmalı.
- **manual only**: Şimdilik yalnızca adayın resmi sayfaya gitmesi önerilir.
- **unsupported**: İzinli yöntem mevcut mimarinin kapsamı dışında veya açıkça yasak.
- **unverified**: Resmi ilan kanalı veya teknik özellik yeterince doğrulanamadı.

Aşağıdaki kurum tablolarında ortak kurallar geçerlidir. API/RSS bilgisi “yok” olarak kesinleştirilmemiştir; “belgelenmedi” ifadesi araştırmada doğrulanmış bir açık entegrasyon sözleşmesi bulunamadığını belirtir. Her kurum için otomatik çekme, saklama, özet çıkarma ve yeniden yayımlama izinleri doğrulanmamıştır. Kuruma özel kullanım koşulları, kota ve lisans ayrıca yazılı olarak teyit edilmelidir. Manuel kullanım yalnızca kaynak adı ve resmi genel bağlantının aday tarafından açılmasıdır. Üçüncü taraf ilan metni kopyalanmaz. Alanlar resmi sayfalarda görülen veya açıkça belgelenen bilgiler olup bir API şeması değildir. “Bilinmiyor” olan alanlar tahmin edilmemelidir.

Zorluk: düşük = genel bağlantı veya belgelenmiş basit API, orta = çoklu sayfa/dönüşüm veya yetkili feed, yüksek = özel anlaşma veya farklı ilan dokümanları. Oturum sütunu görüntüleme ve başvuru ayrımını belirtir; doğrulanmayan başvuru gereksinimleri bilinmiyor olarak bırakılmıştır.

## Bankalar

| Kaynak ve resmi kanıt | API/RSS veya yöntem | Oturum | Görülen alanlar ve hedef fırsat | Entegrasyon zorluğu | Durum |
|---|---|---|---|---|---|
| [Akbank](https://kariyer.akbank.com/shared/advert-list) | Belgelenmedi, manuel | Liste açık; hesap kaydı mevcut | Başlık, şehir, çalışma biçimi, son tarih; genç yetenekler | Orta | manual only |
| [İş Bankası](https://www.isbank.com.tr/bankamizi-taniyin/iste-kariyer) | Belgelenmedi, manuel | Bilgi açık; başvuru bilinmiyor | Başlangıç seviyesi işe alım, pozisyon kategorileri; ilan şeması belirsiz | Orta | manual only |
| [Ziraat Bankası](https://www.ziraatbank.com.tr/tr/bankamiz/insan-kaynaklari/duyurular) | Belgelenmedi, manuel duyuru | Duyuru açık; staj Kariyer Kapısı üzerinden | Duyuru başlığı, sınav ve sonuç tarihleri; uzman yardımcılığı ve staj | Yüksek | manual only |
| [Garanti BBVA](https://kariyer.garantibbva.com.tr/) · [SSS](https://kariyer.garantibbva.com.tr/sikca-sorulan-sorular) | Belgelenmedi, manuel | Liste açık; başvuru ve takip hesabı | Pozisyon, lokasyon, iş alanı, kurum, deneyim, çalışma biçimi; öğrenci programları | Orta | manual only |
| [VakıfBank](https://www.vakifbank.com.tr/tr/bankamiz/hakkimizda/insan-kaynaklari/kariyer/bankacilik-ilanlari) | Belgelenmedi, manuel duyuru | Sayfa açık; başvuru kanala göre | Bankacılık ilanları; detay alanları doğrulanmadı | Yüksek | manual only |
| [Halkbank](https://kariyer.halkbank.com.tr/) · [Başvuru](https://basvuru.halkbank.com.tr/) | Belgelenmedi, manuel | Tanıtım açık; başvuru kimlik/parola/doğrulama kodu | Yeni mezun pozisyonları; sınav ilanlarında unvan, ikamet, eğitim koşulu | Yüksek | manual only |
| [Albaraka Türk](https://albaraka.hrpeak.com/) | HRPeak aday portalı; veri entegrasyonu belgelenmedi | Portal açık; değerlendirme giriş kodu ile | Açık pozisyonlar, aday profili; ilan detay şeması bilinmiyor | Orta | manual only |

Bankalarda sınav sonuçları ve genel özgeçmiş çağrıları aktif iş olarak kataloglanmamalı. Staj ve teknoloji rolleri seçilmeli, sınav takvimleri aday bağlantısına bırakılmalı.

## Savunma

| Kaynak ve resmi kanıt | API/RSS veya yöntem | Oturum | Görülen alanlar ve hedef fırsat | Entegrasyon zorluğu | Durum |
|---|---|---|---|---|---|
| [ASELSAN](https://www.aselsan.com/tr/kariyer) | Belgelenmedi, manuel | Tanıtım açık; başvuru bilinmiyor | Program adı, öğrenci/yeni mezun ayrımı, staj türü | Orta | manual only |
| [HAVELSAN](https://kariyer.havelsan.com.tr/) · [Alım süreci](https://www.havelsan.com/tr/alim-sureci) | KOVAN aday portalı; API belgelenmedi | Bilgi açık; aday işlemleri portalda; giriş ayrıntısı bilinmiyor | İşe alım kriterleri, eğitim/deneyim koşulları | Yüksek | manual only |
| [ROKETSAN](https://kariyer.roketsan.com.tr/) | Aday portalı; API belgelenmedi | Açık pozisyon girişi; değerlendirme kodu | Program adı, mühendislik veya MYO staj türü | Orta | manual only |
| [TUSAŞ](https://kariyer.tusas.com/) | Belgelenmedi, manuel | Bilgi açık; başvuru bilinmiyor | Staj, Ar-Ge ve işe alım programları; ilan alanları bilinmiyor | Orta | manual only |
| [STM](https://www.stm.com.tr/tr/merak-ettikleriniz) | Portal ve SavunmaKariyer bağlantıları; API belgelenmedi | SSS açık; dış sistem başvuru kuralları geçerli | StarTeaM, lisans düzeyi, başvuru kanalı | Yüksek | manual only |

Vatandaşlık, güvenlik ve eğitim şartları ilana özel olabilir. Bunlardan otomatik uygunluk sonucu çıkarılmamalı.

## Teknoloji

| Kaynak ve resmi kanıt | API/RSS veya yöntem | Oturum | Görülen alanlar ve hedef fırsat | Entegrasyon zorluğu | Durum |
|---|---|---|---|---|---|
| [Turkcell](https://kariyerim.turkcell.com.tr/genc-yetenek) | Belgelenmedi, manuel | Program sayfası açık; başvuru bilinmiyor | Staj, yarı/tam zaman, mezuniyet ve deneyim kriteri | Orta | manual only |
| [Türk Telekom](https://turktelekomkariyer.com.tr/) · [Resmi portal açıklaması](https://medya.turktelekom.com.tr/turk-telekom-da-ise-alimlar-tamamen-dijital/) · [Genç mühendis programı](https://medya.turktelekom.com.tr/turk-telekom-gelecegi-genclerle-birlikte-insa-ediyor/) | Santral aday sistemi; API belgelenmedi | Duyuru açık; başvuru bilinmiyor | Program, bölüm, mezuniyet ve tarih | Orta | manual only |
| [Trendyol](https://careers.trendyol.com/join-us) | Resmi sayfa Lever başvurusunu doğruluyor; Lever Postings API aday yöntem | Kariyer açık; API GET için anahtar yok; aday başvurusu ayrı | Teknoloji ekipleri, pozisyon kategorileri; Lever şeması aşağıda | Orta | permission required |
| [Hepsiburada](https://kurumsal.hepsiburada.com/tr/hakkimizda/kariyer) | Belgelenmedi, manuel | Tanıtım açık; başvuru bilinmiyor | Teknoloji ve gelişim programları; doğrudan ilan alanları bilinmiyor | Orta | manual only |
| [Canonical](https://canonical.com/careers) · [Arama](https://canonical.com/careers/results) | Greenhouse bağlantısı olası, board kimliği doğrulanmadı; manuel | İlanlar açık; başvuru bilinmiyor | Başlık, departman, açıklama, bölge/uzaktan | Orta | manual only |
| [Insider One](https://insiderone.com/open-positions/) · [Lever ilan panosu](https://jobs.lever.co/insiderone/) | Lever Postings API aday yöntem; pano ile işveren ilişkisi resmi sayfadan tekrar doğrulanmalı | Açık liste; API GET anahtarsız; başvuru ayrı | Başlık, şehir, istihdam ve çalışma biçimi | Orta | permission required |
| [OBSS](https://obss.tech/en/new-graduates/) · [CodeCamp](https://obss.tech/en/codecamp/) | Belgelenmedi, manuel | Program bilgisi açık; başvuru bilinmiyor | Yeni mezun, bölüm, Java ve diğer teknoloji programları | Orta | manual only |

Uzaktan veya EMEA etiketini Türkiye'de istihdam hakkı olarak yorumlama. Canonical için işverenin ülke kapsamı açık olmalı.

## Teknokentler

| Kaynak ve resmi kanıt | API/RSS veya yöntem | Oturum | Görülen alanlar ve hedef fırsat | Entegrasyon zorluğu | Durum |
|---|---|---|---|---|---|
| [ODTÜ Teknokent ATOM](https://www.atom.org.tr.odtuteknokent.com.tr/) | Bağımsız firmaların kendi kariyer kanalları; ortak feed doğrulanmadı | Bilgi açık; firma başvuruları ayrı | Firma, faaliyet alanı; iş/staj programı şirket bazlı | Yüksek | manual only |
| [Bilkent Cyberpark](https://www.cyberpark.com.tr/kurumsal/hizmetler-icerik-8) · [Üniversite kanıtı](https://w3.bilkent.edu.tr/web/kalite_guvencesi/kidr_kanitlari/2026/C/%5B5%5DC.1.1.3.Cyberpark.pdf) | Bilkent Kariyer Merkezi iş birliği; API doğrulanmadı | Bilgi açık; platform erişimi bilinmiyor | Firma eleman/stajyer ihtiyacı; ilan şeması bilinmiyor | Yüksek | manual only |
| [Hacettepe Teknokent](https://hacettepeteknokent.com.tr/tr) | Kariyer/ilan sayfası ve API doğrulanmadı | Kurum sitesi açık; başvuru bilinmiyor | Kurumsal haberler; ilan alanı doğrulanmadı | Yüksek | unverified |
| [Ankara Teknokent](https://www.ankarateknokent.com/kariyer-portali/hakkinda) | Öğrenci ve firma kariyer portalı; izinli ortak feed görüşülebilir | Bilgi açık; Ankara Üniversitesi öğrencilerine yönelik portal | Bölüm, sınıf, çalışma şekli, staj/iş türü | Orta | permission required |
| [Malatya Teknokent](https://malatyateknokent.com.tr/malatya-teknokent/hakkimizda) | Firma rehberi; kariyer sayfası/API doğrulanmadı | Kurum bilgisi açık; firma başvurusu bilinmiyor | Firma ve faaliyet alanı; iş ilanı şeması yok | Yüksek | unverified |

Teknokent işletmecisinin izni yanında ilanı veren firmanın yeniden yayın yetkisi ve öğrenci erişim şartları doğrulanmalı. Firma dizinleri ilan listesine dönüştürülmemeli.

## Kamu

| Kaynak ve resmi kanıt | API/RSS veya yöntem | Oturum | Görülen alanlar ve hedef fırsat | Entegrasyon zorluğu | Durum |
|---|---|---|---|---|---|
| [Kariyer Kapısı](https://kariyerkapisi.gov.tr/isealim) | Resmi arama portalı; API/RSS belgelenmedi | İlan filtreleri açık; başvuru giriş gerektirebilir | Kurum/birim, ilan türü, il, bitiş tarihi | Yüksek | manual only |
| [ÖSYM](https://osym.gov.tr/) · [KPSS kılavuzu](https://osym.gov.tr/kpss-20262-bazi-kamu-kurum-ve-kuruluslarinin-kadro-ve-pozisyonlarina-yerlestirme-yapmak-icin-tercih-kilavuzu-ve-tablolar) · [AİS](https://ais.osym.gov.tr/) | Kılavuz ve tablolar; açık ilan API'si doğrulanmadı | Kılavuz açık; tercih için aday kimliği ve şifre | Kadro, eğitim düzeyi, nitelik kodu, tercih tarihleri | Yüksek | manual only |
| [Yerel Yönetimler Genel Müdürlüğü](https://yerelyonetimler.csb.gov.tr/) · [Örnek duyuru](https://yerelyonetimler.csb.gov.tr/aydin-buyuksehir-belediye-baskanligina-ilk-defa-atanmak-uzere-memur-alim-ilani-duyuru-472407) | Duyuru ve ek doküman; API/RSS belgelenmedi | Duyuru açık; başvuru belediye kanalına göre | Unvan, kadro adedi, nitelik, KPSS türü ve taban puanı | Yüksek | manual only |
| [İŞKUR](https://www.iskur.gov.tr/) · [İş arayan kılavuzu](https://statik.iskur.gov.tr/docs/iskur.kullanim.kilavuzu.isarayan.pdf) · [e-Şube](https://esube.iskur.gov.tr/) | Resmi arama hizmeti; üçüncü taraf açık API doğrulanmadı | Açık iş arama belgelenmiş; kişisel eşleşme için giriş | Talep numarası, anahtar kelime, iş ilanı; detay şeması doğrulanmadı | Yüksek | manual only |

KPSS tercih dönemleri genel ilanlardan farklıdır. Başvuru kılavuzu, nitelik kodları ve son tarih orijinal kanalda kontrol edilmeli. Kamu ilanı olması yeniden kullanım iznini kanıtlamaz.

## ATS entegrasyonları

| Sağlayıcı / resmi belge | İlan panosu ve okuma yöntemi | Kimlik doğrulama | Kullanım sınırı | Alanlar | Zorluk / durum |
|---|---|---|---|---|---|
| [Greenhouse Job Board API](https://docs.greenhouse.io/job-board.html) | İşverene özel pano; GET https://boards-api.greenhouse.io/v1/boards/{board_token}/jobs | GET anahtarsız, başvuru POST Basic Auth | İşverenin kariyer sayfası amaçlı belgelenmiş; hız sınırı uygulanabilir; agregasyon izni doğrulanmadı | id, title, location, absolute_url, updated_at, isteğe bağlı içerik ve metadata | Düşük / permission required |
| [Lever Postings API](https://github.com/lever/postings-api) | İşverene özel jobs.lever.co panosu; GET https://api.lever.co/v0/postings/{site}?mode=json; EU için belgede ayrı adres | Yayınlanan ilan GET anahtarsız; başvuru ayrı | Şirkete özel kariyer sitesi amacı, CORS şirket alanlarıyla sınırlı; iç ilanlar yok; agregasyon izni doğrulanmadı | id, text, categories, hostedUrl, applyUrl, workplaceType, açıklama | Orta / permission required |
| [Ashby Job Postings API](https://developers.ashbyhq.com/docs/public-job-posting-api) | İşveren panosu; GET https://api.ashbyhq.com/posting-api/job-board/{JOB_BOARD_NAME} | Kamuya açık GET örneği anahtarsız; [özel API](https://developers.ashbyhq.com/reference/authentication) anahtar gerektirir | Kendi kariyer sayfası amacı; yalnızca listelenen ilanları göster; [özel liste API'si](https://developers.ashbyhq.com/reference/jobpostinglist) listelenmemiş ilanlar da döndürebilir; agregasyon izni doğrulanmadı | title, location, secondaryLocations, department, team, publishedAt, jobUrl, applyUrl, employmentType, isListed | Düşük / permission required |

ATS sağlayıcıları tek bir küresel kariyer panosu sunmaz. Pano kimlikleri işveren tarafından doğrulanmalı, tahmin edilmemeli. Greenhouse ve Lever için yayın tarihi her zaman mevcut olmayabilir. Ashby'de kalıcı kimlik alanı yoksa işverene özel ilan URL'sinin kalıcılığı test edilmelidir.

## İş arama API'leri

| Kaynak ve resmi kanıt | API / yöntem | Kimlik doğrulama | Kullanım ve saklama | Alanlar | Zorluk / durum |
|---|---|---|---|---|---|
| [Jooble Türkiye](https://tr.jooble.org/) · [API başvurusu](https://tr.jooble.org/api/about) · [REST belgeleri](https://help.jooble.org/en/support/solutions/articles/60001448238-rest-api-documentation) | Ülkeye özel REST arama, POST | Türkiye anahtarı e-posta ile verilir | API sonuçlarının sitede gösterimi destekleniyor; özel koşullar, atıf ve cache süresi teyit bekliyor | id, title, company, location, snippet, source, type, salary, link, updated | Orta / permission required |
| [Remotive](https://remotive.com/) · [Public API](https://remotive.com/remote-jobs/api) · [Resmi teknik belge](https://github.com/remotive-com/remote-jobs-api) | GET https://remotive.com/api/remote-jobs, ayrıca RSS | Açık API anahtarsız | Kaynak adı ve Remotive bağlantısı zorunlu, üçüncü taraf platformlarına gönderim ve ilan göstermek için üyelik toplama yasak; cache süresi teyit bekliyor | id, title, company_name, category, job_type, candidate_required_location, publication_date, salary, url, description, company_logo | Düşük / permission required |

### Jooble Türkiye

19 Aralık 2026 kontrolü. [Türkiye API portalı](https://tr.jooble.org/api/about), geliştiricilerin API ile arama yaparak sonuçları kendi internet sitelerinde sunabilmesini açıklıyor. [Bağlantı rehberi](https://help.jooble.org/en/support/solutions/articles/60000922689-how-to-connect-to-the-jooble-rest-api-after-receiving-the-key) ve [REST sözleşmesi](https://help.jooble.org/en/support/solutions/articles/60001448238-rest-api-documentation) bölgesel anahtar kullanımını belgeliyor. Türkiye için bu sözleşmenin bölgesel karşılığı POST https://tr.jooble.org/api/{api_Key}; gerçek çağrı doğrulanmadı. JSON istek alanlarında keywords ve location zorunlu, page ve ResultOnPage isteğe bağlı. Yanıt totalCount ve jobs içerir.

- Erişim: Ülkeye özel API başvuru formu site, ad, pozisyon, e-posta ve telefon ister. Bir Türkiye anahtarı yalnız Türkiye pazarı kapsamındaki sorgular içindir.
- Kota: Ücretsiz planda günlük anahtar/ülke başına 100 istek, UTC gece yarısında yenilenir (Türkiye saatiyle 03.00). Daha yüksek kota için sağlayıcıya başvurulur. 403 geçersiz anahtar, 429 kota aşımı, 404 bulunamayan uç olarak belgelenmiş.
- Gösterim: API portalı arama sonuçlarını kendi tasarımında göstermeye yönelik açık ürün beyanı içerir. Genel [hizmet koşulları](https://tr.jooble.org/info/terms) siteden otomatik veri çekmeyi ve izinsiz kopyalamayı sınırlar. API rehberi ayrıca API kullanım şartlarına uyulmasını ister. Portal beyanı, kalıcı veri arşivi oluşturma veya API verisini başka sitelere dağıtma izni olarak yorumlanamaz.
- Atıf: API yanıtındaki link Jooble ilanına yönelir. CareerRadar her kartta Jooble kaynağını, varsa original source alanını ve değiştirilmemiş bağlantıyı göstermeyi önerir. Resmi API belgelerinde kesin logo/metin zorunluluğu bulunamadı; başvuruda teyit edilmeli.
- Önbellek: Açık belgelerde süre, kalıcı veritabanı, önbellek ve silme koşulları bulunamadı. Başlangıç tasarımı canlı sorgu, geçici yanıt ve izinli en az alanla sınırlıdır. Cache etkinleştirme ayrı izne bağlıdır.
- Portföy uygunluğu: Türkiye odaklı ücretsiz kamuya açık portföy için birinci aday. Ücretli olmayan kullanım tek başına özel lisans sağlamaz. Projenin URL'si, kullanım örneği, ziyaretçi görünürlüğü, takip için kalıcı referans, gösterim alanları, atıf ve saklama sınırları kayıt öncesi/aktivasyon sırasında doğrulanmalı. Anahtar verilmesi ve uygun koşullar doğrulanmadan verified sayılmaz.

### Remotive

19 Aralık 2026 kontrolü. [Public API koşulları](https://remotive.com/remote-jobs/api) ve [resmi API deposu](https://github.com/remotive-com/remote-jobs-api) geliştiricilere ilan paylaşma olanağı sağlar. Açık GET yöntemi için API anahtarı gerekmez. Ücretli özel API ayrı bir üründür.

- Kota: Sağlayıcı günde en fazla 4 çağrı önerir; dakikada 2 çağrının üzeri engellenebilir. İlanlar 24 saat gecikmeli yayımlanır. category, company_name, search ve limit filtreleri belgelenmiş.
- Gösterim ve atıf: Kaynak adı görünür olmalı ve her ilan Remotive URL'sine yönlendirmeli. Jooble, LinkedIn Jobs, Google Jobs gibi üçüncü taraf sitelere ilan gönderilmemeli. İlanı görme koşulu olarak e-posta veya hesap kaydı toplamak yasak. API ile gelen ilanlar anonim ziyaretçilerce görülebilmeli, kişisel takibin isteğe bağlı üyeliği ilan görünürlüğünü etkilememeli.
- Önbellek: Açık API belgelerinde sayısal TTL veya kalıcı arşiv izni yok. Seyrek çağrı tavsiyesi açıkça mevcut ancak bu tavsiye süresiz saklama izni sağlamaz.
- Portföy uygunluğu: Açık paylaşım API'si umut verici. Ancak [genel hizmet koşulları](https://remotive.com/terms-of-use) yeniden dağıtım ve otomatik veri erişimini sınırlar. API'ye özel koşullar paylaşımı desteklerken üçüncü taraf sitelere gönderimi kısıtlar. CareerRadar herkese açık iş agregatörü olduğu için kendi arayüzünde gösterime, kısa süreli cache ve kişisel takip referanslarına izin verildiği sağlayıcıdan açıklığa kavuşturulmalı. Üyelik/abonelik içeriği kullanılmayacak. Kaynak koşullarına göre kapalı.
- Türkiye uygunluğu: candidate_required_location alanında Türkiye veya dünya çapında erişim açıkça belirtilen ve junior/staj/yeni mezun kriterlerine uyan ilanlar seçilmeli. Yalnızca EMEA ifadesi kesin ülke uygunluğu değildir. Global uzaktan rollerin junior hacmi ölçülmedi.

## Sayım ve sonuç

| Kategori | Sayı |
|---|---:|
| Bankalar | 7 |
| Savunma | 5 |
| Teknoloji | 7 |
| Teknokentler | 5 |
| Kamu | 4 |
| ATS | 3 |
| İş arama API'leri (Jooble, Remotive) | 2 |
| Toplam | 33 |

İlk araştırmanın gerçek toplamı 31 idi; 29 ifadesi sayım hatasıydı. İki yeni API ile 33 farklı kaynak vardır. İşveren ve ATS satırları birbirinden ayrı entegrasyon adaylarıdır, bir ilan hacmi ölçümü değildir. Hacettepe ve Malatya iş panoları halen doğrulanmadı. ODTÜ, Cyberpark, STM ve Hepsiburada bağlantıları resmi kurum/başvuru rehberi niteliğindedir. Beş belgelenmiş API ailesi vardır (üç ATS, iki iş arama API'si). Jooble birinci, Remotive ikinci canlı adaydır. CareerRadar için operasyonel olarak verified canlı kaynak sayısı 0; anahtar alınmadı, API çağrısı yapılmadı ve özel izinler doğrulanmadı.
