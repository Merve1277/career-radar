# Kaynak entegrasyon planı

> **22 Aralık 2026 · M5.0** — [Güncel izin matrisi ve pilot sınırları](LIVE_SOURCE_READINESS.md) aşağıdaki erken planların önündedir. Canlı istek yetkisi yoktur. İlk pilot için öneri, ayrı onaydan sonra toplam en fazla üç çağrıdır. İki haftalık ölçüm sonraki bir değerlendirmedir.

19 Aralık 2026 revizyonu için [kaynak envanteri](JOB_SOURCES.md). MVP önceliği Türkiye odaklı en az bir izinli canlı iş API'si, resmi kaynak rehberi, manuel başvuru takibi ve açıkça etiketli test verisidir. Canlı kaynak aktivasyonu koşullara bağlıdır. Kullanıcının onayından sonra başvuru ve koşul teyidi yapılabilir.

| Öncelik | Aday | Neden | Aktivasyon engeli |
|---|---|---|---|
| 1 | Jooble Türkiye | Türkiye arama pazarı, yayın için tasarlanmış REST API | Anahtar, API koşulları, atıf ve saklama teyidi |
| 2 | Remotive | Anahtarsız uzaktan iş API'si | Agregatör gösterimi ve cache kapsamı teyidi; Türkiye uygunluğu |
| 3 | Trendyol ve Insider One / Lever | Türkiye teknoloji rolleri, ortak adaptör | İşveren/ATS izinleri, pano kimliği ve bölge |
| 4 | Ankara Teknokent / izinli feed | Yerel staj ve yeni mezun fırsatları | Portal/firma izni, öğrenci kapsamı |
| 5 | Greenhouse / Ashby | Belgelenmiş pano API'leri | Türkiye'ye uygun işveren ve izin |

Jooble anahtar/izin alınırsa öncelikli canlı kaynak. Remotive şartları teyit edilirse ikinci seçenek veya yedek. İkisi gecikirse kaynak rehberi ve kişisel takip canlı olarak kullanılabilir; sentetik ilanlar ayrı demo modunda kalır.

## Jooble ve Remotive teknik planı

Jooble arama tabanlı olduğundan her sorgu yalnızca ilgili sonuç kümesini temsil eder. Mevcut tam liste adaptörü ve iki taramada kaybolan ilanı kapatma algoritması Jooble'a uygulanamaz. İlk sürümde izin verildiğinde sunucu aracılı canlı arama kullanılır. Sabit günlük 80 istek uygulama bütçesi, 20 istek hata/operatör rezervi olarak ayrılır; tüm upstream istekleri, sayfaları ve tekrarları say. Anahtara bağlı bütçe UTC gece yarısında yenilenir. Kota dolunca kullanıcıya durum gösterilir, yeni istek gönderilmez. 429 durumunda yeniden deneme fırtınası oluşmaz. 403 durumunda kaynak durdurulur.

Jooble alan eşleştirmesi: externalId = id, title = title, company = company, location = location, applyUrl = link, source = Jooble ve varsa source değeri. updated güncelleme anıdır, postedAt yerine yazılmaz. İlanın kapanış tarihi veya arama sonucunda bulunmaması kapanış kanıtı değildir. Sadece izin verilen alanlar görüntülenir.

Remotive için en fazla 2 planlı tam liste çağrısı/gün başlangıç önerisi (sağlayıcı tavsiyesi en fazla 4/gün). Her çağrıda kota ve hata davranışını kontrol et. Teknoloji ve Türkiye uygunluğu filtrelemesi yerelde yapılır. Yanıt eksik veya limitli ise kapanış çıkarımı yapılmaz. externalId = id, title = title, company = company_name, applyUrl = url, postedAt = publication_date, workMode = REMOTE. candidate_required_location ayrıca uygunluk değerlendirmesinde kullanılır. Her ilan üzerinde Remotive kaynak adı ve özgün bağlantı görünür. Kamuya açık sonuçların görünmesi için hesap gerekmez.

Önbellek süresi iki API için de doğrulanmadı. Jooble canlı arama yanıtı dışında kalıcı katalog oluşturma; yalnızca izinli takip referanslarını sakla. Remotive için kısa süreli snapshot süresi, saklama/çıkarma koşulları ve yeniden yayın izni kesinleşene kadar entegrasyon kapalı kalır. İzinli TTL dolduğunda içeriği göstermeyi bırak ve izin süresine uygun sil. Tam API yanıtlarını test fixture, log, dışa aktarım veya başka ilan platformuna dönüştürme.

## M2.2 Jooble adapter sözleşmesi ve test kapsamı

20 Aralık 2026 kontrolü: [resmi REST dokümanı](https://help.jooble.org/en/support/solutions/articles/60001448238-rest-api-documentation) ve [Türkiye portalı](https://tr.jooble.org/api/about) bölgesel POST sözleşmesini ve ücretsiz günlük 100 istek kotasını destekler. Uygulamanın request DTO'su keywords, location, page (1 tabanlı) ve ResultOnPage (1–50) alanlarını gönderir. Diğer opsiyonel sağlayıcı filtreleri bu aşamada kullanılmaz.

JoobleHttpClient, yalnız izin kapısından sonra ve güvenli çalışma ortamında çağrılır. JoobleSearchAdapter, JobSearchResult üretir. API anahtarı URL path'inde taşındığı için Spring istemcisi yalnız sabit redacted yolunu görür; gerçek URI sadece son transport katmanında oluşturulur. Hata mesajına cevap gövdesi, gerçek URI veya exception cause eklenmez. Kimlik bilgisi testten veya yapılandırma dosyasından okunmaz. Testler loopback HTTP sunucusu ve rastgele sentetik anahtarlarla çalışır.

Dönüşümde id pozitif long olarak okunur, title ve company ortak JobNormalizer ile temizlenir. location metni korunur; yalnız kesin tanınan Ankara, İstanbul ve İzmir isimleri il koduna dönüşür. Diğer konumlar için il kodu null. Source atfı ve değiştirilmemiş Jooble linki geçici sonuçta tutulur. M2.2, resmi örnekteki https://tr.jooble.org/jdp/{id} biçimini kabul eder; gerçek yanıt pilotunda diğer geçerli link biçimleri değerlendirilmelidir. updated yayın tarihi değildir; postedAt, expiresAt, level, workMode ve skills bilinmeyen alanlardır. Ücret, snippet ve tür alanları DTO tarafından okunabilir fakat ilk sonuç modelinde yayımlanmaz. İzinli alan listesi canlı aktivasyonda kesinleşecektir. Eksik zorunlu alan, hatalı tip, tekrarlı id, geçersiz link, aşırı büyük veya bozuk JSON bütün arama sonucunu INVALID_RESPONSE olarak reddeder. Geçerli boş arama başarılıdır.

80 istek/gün bütçesi V4 ile PostgreSQL'de saklanır ve atomik rezerve edilir. 401/403 kaynak için erişim engeli kaydeder. 429 en az UTC gün sonuna kadar yeni denemeyi engeller, daha uzun geçerli Retry-After dikkate alınır (saniye veya HTTP tarih). Ağ/timeout/5xx hata kodları kontrollüdür; otomatik retry yoktur. Süreli lease, zamanlayıcı ve snapshot retry politikası M2.3 ile yalnız izinli sentetik kaynaklar için uygulanır. Jooble araması zamanlanmaz ve otomatik retry almaz.

## Kimlik bilgileri

Gerçek API anahtarı yalnız sunucu çalışma ortamındaki environment variable (ör. JOOBLE_API_KEY) üzerinden sağlanır. Git, örnek yapılandırma, frontend ortamı, Docker imajı, rapor, CI çıktısı ve ekran görüntüsünde anahtar bulunmaz. API anahtarı URL path'inde geçtiğinden HTTP wire logging, erişim günlükleri, exception, metrik etiketi ve tracing içinde tüm gizli path maskelenmeli. Kaynak ayarı kapalıysa anahtar aranmaz. Mevcut Compose backend ortamına gerçek anahtarı aktarmaz. Yalnız ayrı onay ve izin teyidinden sonra yeni Türkiye anahtarı backend environment variable olarak enjekte edilebilir. Testte yalnız kurgusal değer kullanılır. Remotive açık API için anahtar yoktur.

## İzin ve pilot kontrolü

1. Kaynak sahibi ve ATS şartlarını resmi kanallardan kontrol et. İlan kimliği, başlık, şirket, şehir, çalışma biçimi, yayın/kapanış zamanı ve orijinal bağlantının gösterilmesine yönelik yazılı izin iste. Açıklama, logo, ücret ve iletişim bilgisi için ayrı kapsam gerekir.
2. İzin kaydında işveren ve sağlayıcı, URL/pano kimliği, yayınlanabilir alanlar, hedef kitle, atıf, kota, izin süresi, silme süresi ve iletişim kanalı yer alsın. permission_ref ve review_at alanlarıyla ilişkilendir. Şartlar çelişirse kaynak kapalı kalır.
3. İzin alındığında test ortamında tek küçük listeyi oku; kimlik ve URL kalıcılığını, tam liste/pagination davranışını, kota, hata ve ilan kapanışlarını doğrula. Sadece onaylı host ve kaynak kimliğiyle belgelenmiş okuma yöntemini kullan (Jooble POST, diğer adaylarda GET).
4. İki hafta boyunca izin verilen aralıkta aday staj/yeni mezun/junior teknoloji ilanı, Türkiye uygunluğu, eksik alan ve tekrar oranını ölç. Hedef en az 10 benzersiz uygun ilan, 100% geçerli kaynak URL ve izinli alan, sıfır sahte kapanış. Bu hedefler ölçüm öncesi varsayımdır; hacim düşükse kaynak önceliğini değiştir.
5. Başarılı sözleşme testi, belgelenmiş izin ve gizlilik kontrolünden sonra verified durumuna geçir; iptal, yetki hatası veya süresi dolmuş izin halinde gösterimi ve taramayı durdur.

## Veri dönüşümü

| Alan | Greenhouse | Lever | Ashby |
|---|---|---|---|
| externalId | id | id | Doğrulanmış kalıcı jobUrl veya belgelenmiş kimlik |
| title | title | text | title |
| company | Onaylı pano yapılandırması | Onaylı site yapılandırması | Onaylı pano yapılandırması |
| location | location.name | categories.location | location |
| applyUrl | absolute_url | applyUrl | applyUrl |
| postedAt | first_published varsa | Belgelenmiş yayın zamanı varsa | publishedAt |
| workMode | Açık bilgi varsa | workplaceType varsa | workplaceType/isRemote ve konum kapsamı |
| level, skills | İzinli açık bilgi | İzinli açık bilgi | İzinli açık bilgi |
| expiresAt | Açık kapanış zamanı varsa | Açık kapanış zamanı varsa | Açık kapanış zamanı varsa |

Eksik alan null/boş beceri dizisi. Güncelleme tarihi ilk yayın yerine kullanılmaz. Ashby listelenmemiş kayıtları reddet. Kaynak özelinde birden çok şehir varsa MVP'de ana şehir açıkça belirtilmedikçe şehir null; Türkiye uygunluğu ayrıca kontrol edilir. İşveren dışı başvuru hostu izin kaydına dahil olmalı. HTML düz metne dönüştürülse bile izin kapsamı dışında saklanmaz.

## Demo ve manuel kaynak rehberi

M2.1’de iki yerel fixture uygulanmıştır. SyntheticJobSourceAdapter iki kayıt kümesini bellek içinden okur; ağ erişimi veya ayrı JSON/RSS parser yoktur. Synthetic JSON board ve Synthetic Feed board tamamen kurgusal şirketler ve açıklamalar içerir. Her biri 10 kayıt; üç ortak kalıcı sentetik URL ile 17 benzersiz ilan. Örnek çeşitleri Java stajı, frontend yeni mezun, junior test otomasyonu, yanlış/eksik alan, kapanmış ilan, tekrar ve bölge belirsizliği. URL'ler yalnızca test verisinde .invalid alan adıyla tekilleştirme için kullanılır; kullanıcıya gerçek başvuru URL'si gösterilmez. Demo ve canlı ortam ayrımı korunur.

M3'te ayrı başlık altında resmi kaynak rehberi MVP kapsamına alınır. JOB_SOURCES.md içinde doğrulanmış resmi sayfalar kategori bazında, kurum adı, erişim durumu ve onaylı bağlantıyla listelenir. Kullanıcı bağlantıyı kendi tarayıcısında açar. Rehber ilan aramasının sonucuna, eşleşmeye veya bildirimlere dahil edilmez. Unverified sayfalar kurum rehberi olarak etiketlenir ve ilan panosu gibi sunulmaz. Demo bandı ve ilan etiketi korunur. Rehber ve canlı sorgu değişiklikleri ilgili ürün, mimari, veri modeli ve API taslaklarında tanımlanmıştır.

## M3.3 bağlantı denetimi

Kurum adları, kategoriler, adresler ve izin durumları sources kayıtlarından okunur. backend/src/main/resources/directory-links.properties dosyası JOB_SOURCES.md ile karşılaştırılmış kurum kodu ve HTTPS adresi çiftlerini sınırlar. Kayıt değişirse yeni adres resmi kanıta göre incelenip bu dosya güncellenene kadar bağlantı verilmez. UNVERIFIED kayıtlar bağlantısızdır. ATS, JOB_API ve SYNTHETIC satırları rehberde yer almaz. CareerRadar dış sayfaları çağırmaz. Bağlantı kullanıcı tarafından yeni sekmede açılır ve yönlendiren sayfa bilgisi gönderilmez.

## Manuel takip

M4 kapsamında izinli canlı ilandan veya resmi kaynak rehberinden gelen aday kendi bağlantısını, kısa kişisel başlığını, şirket adını ve takip durumunu elle ekleyebilir. Kullanıcı tarafından girilen bağlantı otomatik çekilmez, başvuru gönderilmez. Kişisel kayıtlar genel kataloğa, eşleşmeye ve bildirime dahil olmaz. API sağlayıcısından alınan takip referansı sadece izinli minimum alanlardan oluşur; izin yoksa kişisel kullanıcı girdisi seçeneği kullanılır. Katalog takibinden bağımsız manual_tracked_jobs tablosu ve /me/manual-tracked-jobs sözleşmesi kullanılır. Kullanıcı kendi durumunu düzenleyebilir ve kaydı silebilir.

## M2.1 kaynak kayıt defteri

V3 migration, JOB_SOURCES.md içindeki 33 kaynağı resmi ad, kategori, URL, araştırma tarihi ve izin durumu ile kayıt altına alır. 23 MANUAL_ONLY, 8 PERMISSION_REQUIRED, 2 UNVERIFIED kaynağın tümü disabled kalır. İki VERIFIED dahili demo kaynağı gerçek kullanım izni olan kaynak sayısına dahil edilmez. Kayıt defteri katalog modülünde okunur. M3.3 genel API’si yalnız kurum rehberi için gerekli alanları dışarı açar. İzin ve canlı erişim politikası sonraki aşamalarda uygulanacaktır.

## M2.3 zamanlama

[İşletim kılavuzu](INGESTION_OPERATIONS.md) global opt-in, izinli kaynak kontrolleri, lease/fencing, kurtarma, Retry-After, bütçe ve JSON günlüklerini tanımlar. Yalnız iki izinli sentetik kaynak scheduled_enabled durumundadır. Gerçek kaynaklar kapalı ve JobSearchAdapter zamanlama dışında kalır. Jooble için mevcut günlük kota ve erişim engeli bağımsız korunur.

## Kabul ölçütleri

- M2: İki yerel fixture tekrar çalıştırıldığında 17 benzersiz ilan korunur; 429/403, eksik tarama, kapanış ve izinsiz kaynak durumları test edilir.
- M3: Rehber bağlantıları resmi hedefe gider, demo ilanlarla karışmaz. İzinli ilk API için anonim ilan görüntüleme, kaynak URL ve atıf, kota sınırı ve log maskeleme testi geçer.
- M4: Kullanıcı dış ilan URL'sini elle kaydeder, başvuru durumunu günceller, başka hesabın kayıtlarına erişemez.
- M6: Canlı kaynak için izin kaydı, güvenli okuma sözleşme testi, kaynak türüne uygun sorgu veya tam tarama testi ve silme testi, pilot hacim ölçümü; en az iki bağımsız izinli kaynak olmadan çok kaynaklı canlı sürüm iddiası yapılmaz.

M5.2 için [Türkiye kaynak stratejisi ve izin matrisi](TURKIYE_SOURCE_STRATEGY.md) geçerlidir. Adaylar ayrıca onaylanana kadar kapalıdır.

M5.3 kapsamında [CSV, JSON ve ATS kabul şartları](AUTHORIZED_FEED_ONBOARDING.md) ile [üç izin taslağı](PERMISSION_REQUESTS.md) hazırlandı. Manuel takip otomatik veri alma izni sağlamaz.
