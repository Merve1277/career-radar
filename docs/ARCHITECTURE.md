# Mimari kararlar

## Dağıtım ve sınırlar

Tek geliştirici ve düşük ilk trafik varsayımıyla tek Java/Spring Boot süreci, tek PostgreSQL veritabanı ve tek sürüm hattı yeterli. Aynı işlemde ilan, kaynak bağlantısı ve bildirim tutarlılığı sağlanabilir. Ayrı mesaj kuyruğu, arama sunucusu ve mikroservis gerekmiyor.

React + TypeScript + Tailwind CSS → aynı kökende /api/v1 → Spring Boot → PostgreSQL

Arayüz filtreleri URL’de tutar, formları ve yükleniyor, boş, hata durumlarını yönetir. Yetki, doğrulama, puanlama ve kaynak erişimi sunucudadır. Üretimde derlenmiş arayüzü Spring Boot sunar. Geliştirmede arayüz sunucusu API’ye vekillik eder.

| Java paketi | Sorumluluk | Kullandığı modül arayüzleri |
|---|---|---|
| identity | OIDC oturumu, hesap ve tercihler | Yok |
| catalog | İlanlar, kaynak kayıtları, arama ve tekilleştirme | Yok |
| ingestion | Zamanlayıcı, izin kontrolü, adaptörler, çalışma geçmişi | catalog |
| tracking | Kişisel takip ve durum değişikliği | catalog |
| matching | Puan ve açıklama üreten saf fonksiyon | Yok, girdi olarak değer nesneleri alır |
| notifications | Yeni eşleşmeler, okundu bilgisi | identity, catalog, matching |
| web | HTTP sözleşmesi, kişiselleştirilmiş sonuçları birleştirme | İlgili servisler |

Her modül kendi tablolarına yazar. Diğer modüller yalnızca açık servisleri çağırır. Web katmanı persistence nesnesi döndürmez. M2.1, M1’de mevcut olan Spring JDBC (JdbcTemplate) ve Flyway ile uygulanır. PostgreSQL upsert, kısıt ve işlem kilitleri nedeniyle bu aşamada ek ORM bağımlılığı eklenmez. Akışlarda ağ çağrısını veritabanı işlemi dışında tut.

## Kimlik sınırı

M4.1 kararında tek OIDC sağlayıcısı ve sunucuda HttpSession kullanıldı. [Kimlik mimarisi](AUTHENTICATION.md) yerel Keycloak kararını, doğrulama zincirini ve üretim öncesi koşulları açıklar. identity modülü issuer ve subject çiftini uygulama UUID’sine dönüştürür. Diğer modüller accounts tablosunu doğrudan okumaz. Katalog, sağlık uçları ve rehber anonim kalır.

## Kaynak kabulü ve toplama

19 Aralık 2026 kaynak araştırmasında yeniden yayın izni doğrulanmış canlı kaynak bulunmadı. [Kaynak entegrasyon planı](SOURCE_INTEGRATION_PLAN.md) canlı adaptörlerin onay kapısını ve dönüşümlerini tanımlar. Her kaynak varsayılan olarak kapalıdır. Etkinleştirmeden önce API veya feed sahibi, izin kanıtı, izinli alanlar, gösterim ve atıf koşulları, saklama süresi, kota, silme yükümlülüğü ve yeniden inceleme tarihini kaydet. Erişilebilirlik tek başına izin değildir. Süresi dolan veya iptal edilen kaynağı durdur, gösterimden çıkar ve gerektiğinde verisini sil. Oturum çerezi devralma, CAPTCHA aşma veya izinsiz tarama yok.

JobSourceAdapter.fetch(cursor, limit) bir sayfa kayıt, nextCursor ve tamamlanma bilgisi döndürür. Her kayıt externalId, title, company, location, level, workMode, skills, applyUrl, postedAt ve varsa expiresAt taşır. Sağlayıcıya özel alanları adaptör dönüştürür. M2.1’de tek SyntheticJobSourceAdapter uygulamasının iki ayrı yerel fixture örneği kullanılır (DEMO_JSON ve DEMO_FEED). Gerçek JSON/RSS ayrıştırıcıları ve ağ erişimi ertelenmiştir. Canlı bağlantı ayrı yapılandırılır. Yalnızca onaylı HTTPS hedeflerine çık, yönlendirmeleri kapat, yanıt boyutunu sınırla. HTML yerine düz metin göster.

Aşağıdaki otomatik tarama ve HTTP davranışları genel hedeflerdir. M2.1, M2.2 ve M2.3 uygulama sınırları ayrı belirtilmiştir.

1. Spring Scheduler her dakika zamanı gelen kaynakları bulur. Varsayılan aralık altı saat, sağlayıcı sınırı önceliklidir. Kaynak satırını atomik olarak süreli kilitle. Kilidi yenile ve yazarken sahiplik belirtecini kontrol et. Süresi dolan çalışmayı başarısız işaretle.
2. Zamanlanmış katalog taraması yalnızca küçük, tam liste sunan kaynakları destekler. Sayfaları sırayla al. Bağlantı için 5, yanıt için 20 saniye sınırı koy. Ağ ve 5xx hatalarında gecikmeyi artırarak en fazla iki tekrar yap. 429 için Retry-After süresini bekle. 401/403 durumunda kaynağı durdur ve işletmeciye bildir.
3. Geçerli kayıtları kısa işlemlerle güncelle. Hatalı kayıtların yalnızca nedenini ve sayısını kaydet. Tekrarlanan imleç, eksik sayfa, geçersiz kayıt veya beklenmedik boş liste varsa çalışmayı eksik say. Sonraki çalışmayı baştan başlat. Eksik taramada kayıp ilan sayacını artırma.
4. Açık kapanış veya süre sonu kaynağı pasif yapar. Aksi halde iki ardışık başarılı tam taramada bulunmayan kayıt pasif olur. Son başarı iki aralığı aşarsa güncellik uyarısı göster. Yalnızca gösterim izni süren aktif kayıtları listele.

## M2.1 uygulanan katalog ve ingestion sınırları

- catalog modülü SourceRegistry, SourceRepository, JobRepository, ListingRepository, JobNormalizer ve CatalogService ile sources, jobs, listings tablolarını yönetir. ingestion modülü JobSourceAdapter, JobPage, IngestionService ve IngestionRunRepository ile çalışmaları yönetir. Katalog sınıfları ingestion repository'lerine erişmez.
- Kaynak kaydında VERIFIED, MANUAL_ONLY, PERMISSION_REQUIRED, UNVERIFIED durumları vardır. Araştırılan 33 gerçek kaynağın hepsi kapalıdır. Yalnız iki VERIFIED/SYNTHETIC kaynak için dahili fixture izni vardır. IngestionService gerçek kaynakları, registry'de izin verilmiş olsa dahi M2.1'de reddeder.
- Varsayılan açılış sadece migrations uygular. Açıkça careerradar.ingestion.demo-run=true verildiğinde ApplicationRunner iki yerel snapshot okur. HTTP veya zamanlanmış tetikleyici yoktur.
- Adaptör sayfa başına en fazla 100 kayıt, en fazla 20 sayfa alır. Eksik, tekrarlanan, geçersiz cursor ve beklenmedik boş snapshot güvenli hata kodları üretir. Tam olmayan ve hatalı kayıt içeren çalışmalarda eksik ilan sayacı artmaz. Hatalı kaydın ham içeriği loglanmaz.
- Her kaynak için RUNNING satırına kısmi benzersiz indeks uygulanır. Fetch veritabanı işlemi dışında gerçekleşir. Küçük snapshot yazımı kısa transaction ve PostgreSQL advisory transaction lock ile seri hale gelir. Katalog değişiklikleri ve ingestion sonucu aynı transaction'da tamamlanır; yazma hatasında geri alınır ve çalışma FAILED olarak işaretlenir.
- Sonuçlarda fetched, accepted, rejected ve errorCode kaydedilir. SUCCESS, PARTIAL, FAILED durumları yanında RUNNING izlenebilir. Başarısız veya boş snapshot ilan kapatmaz; iki başarılı tam taramada kaybolan kaynak kaydı pasifleşir. Açıkça verilen expiry tarihi değerlendirilir. Son aktif kaynak kapanınca ilan kapanır.
- M2.1 döneminde RUNNING satırı süreç kesintisinde kalabiliyordu. M2.3 lease ve kurtarma katmanı bunu kontrollü sentetik taramalar için çözer. M2.2 Jooble teslimi bağımsız arama adaptörü ile sınırlıdır.

## M2.3 zamanlayıcı ve süreli lease

- IngestionSchedulerConfiguration global ayar false iken oluşmaz. Scheduler yalnız SourceRegistry tarafından izinli olarak dönen ve scheduled_enabled işaretli sentetik kaynakları değerlendirir. Adapter supportsScheduledIngestion() ayrıca zorunludur. JobSearchAdapter bu akışa dahil edilmez.
- IngestionLeaseService ve IngestionLeaseRepository, ingestion_source_state satırını PostgreSQL FOR UPDATE ile kilitler. Kaynak başına bir aktif lease ve RUNNING satırı bulunur. Token runId'dir. PostgreSQL saatiyle claim/renew/release yapılır. Due zamanı ingestion_source_state.next_run_at alanında, kaynak interval_minutes değeri sources tablosundadır.
- Fetch ve retry beklemeleri transaction dışında yapılır. Her deneme öncesinde sahiplik ve izin tekrar kontrol edilir, bütçe rezerve edilir. Katalog commit'inden önce lease fence alınır; katalog değişikliği, run sonucu ve lease release aynı transaction içinde yapılır. Eski token ile yazma veya finish yapılamaz. Süresi dolan çalışma kurtarma sırasında FAILED/LEASE_EXPIRED olur.
- Sayfa başına 2 ek retry, üstel backoff ve jitter. Geçici ağ/zaman aşımı/servis hataları retry alabilir. RATE_LIMITED ve uzun Retry-After ipuçları gelecekteki due zamanına taşınır. ACCESS_DENIED kalıcı engel oluşturur. Günlük sentetik attempt bütçesi kalıcı ve UTC bazlıdır, retry dahil bütün denemeler sayılır. Jooble'ın kendi API kotası ayrı kalır.
- Run geçmişinde attempts, retries, fetched, processed (accepted + rejected), duration_ms, status ve güvenli errorCode alanları tutulur. JSON günlükler ve işletim prosedürleri [INGESTION_OPERATIONS.md](INGESTION_OPERATIONS.md) içinde açıklanır.

## Arama tabanlı kaynak ve kişisel takip

M2.2’de ingestion modülünde JobSearchAdapter ile JoobleSearchAdapter ayrı arama sözleşmesi olarak uygulanmıştır. JobSearchQuery bir tabanlı page ve size taşır. JoobleRequest ve JoobleResponse sağlayıcı DTO'larıdır. JobSearchResult içindeki JobSearchHit mevcut NormalizedJob modelini, özgün Jooble bağlantısını, kaynak kodunu ve konum bilgisini taşır. Jooble SearchAdapter hiçbir zaman JobSourceAdapter veya CatalogService.applySnapshot üzerinden çalışmaz. Eksik veya boş arama sonucu hiçbir ilanı kapatmaz.

JoobleConfiguration yalnız careerradar.jooble.enabled=true durumunda adaptörü kurar. İzin kapısı kaynak türünü, enabled/VERIFIED durumunu, belgelenmiş izin referansını ve geçerli inceleme tarihini kontrol eder. Başarısız kapıda anahtar okunmaz ve HTTP isteği kurulmaz. Anahtar sadece JOOBLE_API_KEY process environment üzerinden alınır.

JoobleHttpClient bağımsız Spring RestClient ve JDK transport kullanır. Spring katmanında /api/redacted yolu, observation registry NOOP, sabit Türkiye hostu; son transportta gerçek path kullanılır. Kimlik bilgisi hata nedeni olarak taşınmaz. HTTP 401/403, 429, 5xx, diğer durumlar, geçersiz yanıt, ağ hatası ve zaman aşımı sabit kodlarla temsil edilir. Yönlendirmeler kapalıdır; başarılı yanıt 1 MiB ile sınırlıdır. 5 sn bağlantı, 20 sn yanıt süresi vardır. HTTP wire/debug logları açıkken veya eksik/uygunsuz anahtar ile istek yapılmaz.

V4 migration JoobleQuotaRepository için kaynak başına UTC gün ve atomik istek sayacı, blocked_until ve access_denied durumunu saklar. İstekten önce 80 günlük uygulama bütçesi rezerve edilir. Hatalar dahil denemeler sayılır. 429 için en az sonraki UTC gece yarısına kadar, varsa daha uzun Retry-After süresi boyunca yeni çağrı engellenir. 401/403 erişimi kalıcı olarak engeller; operatörün izin/anahtar incelemesi sonrası ayrı kurtarma akışı gereklidir. Depolama hatasında istek gönderilmez. Otomatik yeniden deneme yoktur.

 Web katmanı izinli arama sonuçlarını katalogdan ayrı kaynak görünümünde sunacaktır. Sunucu tarafında günlük kota sayacı, kısa zaman aşımı ve gizli URL path maskelemesi uygulanır. Sorgu sonuçlarından ilan kapanışı çıkarılmaz. İzinli saklama koşulları belirlenene kadar yanıtlar kalıcı kataloğa yazılmaz. Remotive için tam snapshot taraması ancak saklama ve gösterim izni doğrulanınca etkinleşir. Kaynak rehberi uygulamada yapılandırılmış kurum adı, kategori ve resmi URL içerir. Tracking modülü kullanıcı tarafından elle eklenen ilan bağlantılarını ayrı sahiplik sınırı içinde yönetir. URL otomatik çekilmez. Bu kayıtlar katalog, eşleşme ve bildirim işlerine dahil edilmez.

## Tekilleştirme

Önce (sourceId, externalId) ile aynı kaydı güncelle. Kaynaklar arasında yalnızca aynı ortamda, aynı normalize şirket ve aynı ilana özgü kalıcı başvuru URL’si varsa birleştir. URL’de host adını küçült, yalnızca bilinen izleme parametrelerini çıkar, ilan kimliği taşıyan parametreleri koru. M2.1 yalnız https ve .invalid host altında /jobs/{id} biçimindeki tekil fixture URL’lerini dedup anahtarına dönüştürür. Başvuru URL’si demo listing satırına yazılmaz. SHA-256 anahtarı normalize şirket ve karşılaştırılabilir URL’den oluşur. Kimlik değişirse kaydı reddet, eski ilişkiyi koru. Genel kariyer bağlantısı veya belirsiz anahtarda ayrı tut. Şirket ve başlıkta Unicode normalizasyonu, Türkçe harf dönüşümü ve boşluk sadeleştirmesi uygula. Benzer başlık tek başına yeterli değildir.

Benzersiz anahtar çakışmasında mevcut ilanı tekrar oku. En son doğrulanan aktif kaydı göster, eşitlikte kaynak kimliğini kullan. Tüm geçerli atıfları koru. Son kaynak kapanırsa ilan kapanır. Yeniden açılırsa takipler korunur. Kimliği çelişen güncellemeyi incelemeye ayır.

## Eşleşme ve bildirim

Girilen tercihler için ağırlıklar beceri 50, seviye 20, şehir 15, çalışma biçimi 15. Beceri katkısı ortak beceri sayısının tercih edilen beceri sayısına oranıdır. Diğerleri tam eşleşmede 1, aksi halde 0. İlan alanı eksikse katkı 0. Puan, ağırlıklı toplamın girilen ağırlıklara bölünüp 100 ile çarpılması ve en yakın tam sayıya yuvarlanmasıyla bulunur. Örneğin yalnızca Java ve SQL ile junior seçen aday için Java içeren junior ilan 64 puandır. Tercih yoksa puan null olur. Puan işe alınma olasılığı değildir. Liste sayfasında yalnızca dönen ilanları puanla.

Her 15 dakikada bildirimleri açık profiller için son taramadan beri ilk kez yayımlanan açık ilanları değerlendir. İlk açılışta başlangıç zamanı şimdi olur. En az bir beceri ortaksa ve puan en az 70 ise uygulama içi bildirim ekle. Kullanıcı başına tarama zamanını ve eklemeleri aynı işlemde kaydet. Gecikmiş işlemler için son aralığı tekrar tara, benzersiz anahtarla tekrarları engelle. Tercih değişiminde geçmişi gönderme. Kapatma yeni üretimi durdurur.

## Güvenlik, gizlilik ve işletim

- Spring Security ile tek OIDC sağlayıcısı ve sunucu oturumu kullan. State, nonce ve callback doğrulamasını kütüphaneye bırak. Secure, HttpOnly, SameSite=Lax çerez, yazmalarda CSRF kontrolü, aynı köken, TLS ve istek hız sınırı uygula. Oturum kapatınca oturumu geçersiz kıl.
- Kimliği oturumdan al. Her kişisel sorguyu kullanıcıyla sınırla. Parametreli sorgular, alan uzunluğu sınırları ve güvenli dış bağlantılar kullan. Token, profil, arama metni ve ham kaynak yanıtını loglama.
- Yalnızca sağlayıcı kimliği ve isteğe bağlı tercihleri sakla. Hesap silmede ilişkili kayıtları sil ve oturumu kapat. Canlı öncesinde KVKK açısından aydınlatma, işleme dayanağı, aktarım, saklama ve silme süreçlerini uzmanla doğrula.
- Docker Compose ile TLS vekili, uygulama ve dışarıya kapalı PostgreSQL çalıştır. Sırları çalışma anında ver. Ayrı migration ve sınırlı uygulama rolleri kullan. CI testlerden sonra sürümlü imaj üretir. Dağıtım öncesi yedek al, geriye uyumlu migration uygula, readiness başarısızsa önceki imaja dön.
- Günlük şifreli yedek ve önerilen 7 günlük döngü için geri yüklemeyi izole ortamda dene. Silinen hesapları geri açmamak için geri yükleme öncesi silme kayıtlarını yeniden uygula. Saklama süreleri onay bekliyor.
- Yapılandırılmış loglarda requestId veya runId kullan. Hata oranı, gecikme, son başarılı tarama, reddedilen kayıtlar ve bildirim gecikmesini izle. İki tarama aralığı boyunca başarı yoksa uyar. Sağlık uçları sır veya ayrıntılı hata göstermemeli.

## M4.4 takip sınırı

tracking yalnız applications ve application_history verisini yönetir. catalog.SavedOpportunity hesap, kayıtlı ilan ve kaynak görünürlüğünü doğrulayan açık servis sınırıdır. Kayıt oluşturma sırasında ilgili kayıtlı ilan ilişkisi paylaşım kilidiyle okunur. Manuel kayıtlar katalog oluşturmaz. Durum geçmişi veritabanı işlemiyle atomiktir. Harici bağlantı doğrulaması URI ayrıştırmasıyla sınırlıdır. Başvuru iletimi, sayfa indirme veya arka plan taraması yoktur.
