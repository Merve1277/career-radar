# HTTP API taslağı

> **M5.1** — GET /api/v1/monitoring yerel katalog güncelliğini, son başarıyı, sonraki planı ve son çalışma sayaçlarını döndürür. GET /api/v1/me/notifications?page=0 oturum sahibinin 20 kayıtlık geçmişini, hasMore, baseline, enabled ve unread alanlarını döndürür. GET /api/v1/me/notifications/unread yalnız sayıyı döndürür. PUT /api/v1/me/notifications/preferences gövdesi `{"enabled":true}` veya false, PUT /api/v1/me/notifications/{id}/read idempotenttir. Yazmalar CSRF gerektirir ve başarılıysa 204 döner. Başka hesaba ait kimlik 404 döner.

> **M5.0.2** — GET /api/v1/jobs için view=REAL veya DEMO, source=JOBICY, DEMO_JSON veya DEMO_FEED ve eligibility=TURKIYE, WORLDWIDE veya UNCONFIRMED isteğe bağlıdır. local-live varsayılanı REAL, diğer profillerde DEMO. Sayfa liveEnabled döner. Kart ve detayda isDemo, region, eligibility, sourceLevels, sourceTypes, verifiedAt ve gerçek ilan için applyUrl yer alır. Pano realJobs ve demoJobs sayılarını ayrı döner. Takip başlangıcında demo sunucuda kaynaktan türetilir.

Kök yol /api/v1. M1 operasyonel sağlık uçları bu kökten bağımsız olarak GET /actuator/health/readiness ve GET /actuator/health/liveness yollarında sunulur. Readiness veritabanına bağlıdır; yanıt yalnızca status alanını içerir. JSON, UUID kimlikler, UTC ISO 8601 zamanlar. Enum değerleri [veri modeli](DATA_MODEL.md) ile aynıdır. Türkçe etiketleri arayüz üretir. Tüm kişisel uçlarda hesap oturumdan alınır.

M2.1 katalog ve veri toplama ile M2.2 Jooble arama adaptörü iç Java servisleriyle sınırlıdır. Jooble sorgu katmanı varsayılan olarak kapalıdır; dış HTTP API sözleşmesi ileri aşamadadır. Pano, ilan araması, ilan detayı ve kaynak rehberi uygulanmıştır. M4.1 oturum uçları ile GET /me uygulanmıştır. M4.2 GET ve PUT /me/profile uygulanmıştır. M4.3 /me/saved-jobs uçları uygulanmıştır. M4.4 /me/applications uygulanmıştır. Diğer kişisel uçlar taslaktır. Veri toplama için HTTP ucu bulunmaz. Demo kayıtlar is_demo=true ile saklanır ve apply_url null kalır.

## M3.1 genel bakış (uygulandı)

Herkese açık `GET /api/v1/dashboard` parametre almaz. 200 yanıtı `Cache-Control: no-store` ile aynı PostgreSQL anlık görüntüsünden üretilir. Veri toplama başlatmaz. Depolama erişimi kesilirse 503 ve `DASHBOARD_UNAVAILABLE` kodlu problem yanıtı döner.

- `openJobs`, `internships` ve `cities` açık benzersiz demo ilanlarını, bunlardan seviyesi INTERN olanları ve bilinen farklı şehir kodlarını sayar. Yalnız izinli DEMO_JSON ve DEMO_FEED kaynaklarından etkin, süresi geçmemiş kayıtlar kullanılır. İlan başına en son görülen kayıt seçilir, eşitlikte büyük kayıt UUID’si önceliklidir.
- `recentJobs` ilk yayın zamanı, ardından id azalan sırada en fazla beş kayıt içerir. Alanlar id, title, company, cityCode, level, workMode, firstPublishedAt, lastSeenAt, sourceCode, isDemo. Şehir, seviye ve çalışma biçimi null olabilir. Boş katalogda sayaçlar sıfır ve dizi boştur.
- `sources` iki demo kaynağının ve JOOBLE_TR kaydının code, name, isDemo, available, status ve lastSuccessAt alanlarını içerir. available panoda gösterim iznidir. Ağ sağlığı veya zamanlayıcı durumu ölçülmez. Jooble için false döner. Başarılı aktarım yoksa lastSuccessAt null olur. Başvuru adresi ve izin belgesi iletilmez.

## Oturum ve kaynaklar

| Yöntem ve yol | Erişim | Başarı |
|---|---|---|
| GET /session | Herkes | 200 authenticated, loginAvailable, csrfToken, timeoutSeconds. Önbelleğe alınmaz |
| GET /auth/login | Herkes | 302 sabit /oauth2/authorization/career yolu üzerinden OIDC sağlayıcısına yönlendirme, yapılandırılmamışsa 503 |
| POST /auth/logout | Üye | 204 oturumu sonlandırır |
| GET /me | Üye | 200 yalnız id ve createdAt, oturumsuz 401 |
| GET /jobs | Herkes | 200 açık ilan sayfası |
| GET /jobs/{jobId} | Herkes | 200 job, description, requirements ve sources |
| GET /source-directory | Herkes | 200 kurum adı, kategori, resmi URL ve durum |
| GET /live-jobs | Herkes | 200 izinli canlı API arama sonucu |
| GET /me/profile | Üye | 200 profil veya boş varsayılanlar |
| PUT /me/profile | Üye | 200 profilin tamamını değiştirir |
| DELETE /me/profile (taslak) | Üye | 204 tercihleri kaldırır |
| GET /me/notifications | Üye | 200 bildirim sayfası, isteğe bağlı unread=true |
| PUT /me/notifications/{id}/read | Üye | 204 ilk okuma zamanını korur |
| DELETE /me (taslak) | Üye | 204 yeniden doğrulanmış oturumla hesabı siler |

M4.1 için GET /session yanıtındaki maskelenmiş değeri X-CSRF-TOKEN başlığına yazın. Girişten önceki veya başka oturumdaki değer kabul edilmez. POST /auth/logout başarısı 204, eksik veya geçersiz CSRF 403 döndürür. Geçerli CSRF ile anonim çıkış 401 döner. GET /me hesap seçen parametre kabul etmez, kimlik güvenlik bağlamından alınır. Tarayıcıdaki /account sayfası yalnız uygulama kabuğunu sunar. Hesap verisi bu HTML içinde yer almaz.

OIDC dönüşünü Spring Security yönetir. Giriş sonrası yalnızca uygulama içi göreli yola dön. Yazmalarda X-CSRF-TOKEN başlığı gerekir. Girişten sonra oturum bilgisini yenile. Kişiselleştirilmiş yanıtları paylaşılan önbelleğe koyma. Tarama başlatan herkese açık uç yoktur.

Canlı sorgu GET /live-jobs?source=JOOBLE&q=java&location=Ankara&page=0 biçiminde tasarlanır; backend sağlayıcının belgelenmiş POST sözleşmesini kullanır. İzinli sonuçlar items, page, size, hasNext içerir; her öğe provider, externalId, title, company, location ve applyUrl taşır. Eksik alan null olur; güncelleme tarihi yayın tarihi olarak verilmez. Gelecekte web katmanı sabit JoobleError kodlarını HTTP problem yanıtına dönüştürecektir. Kota dolunca 429 ve güvenli Retry-After, kaynak kapalı veya erişilemezse 503 planlanır. Kaynak referansı geçici ve izinli alanlarla sınırlıdır. İlan için zorunlu üyelik yoktur.


## M3.2 ilan arama (uygulandı)

`GET /api/v1/jobs?q=sql&cityCode=35&level=INTERN&employmentType=INTERNSHIP&workMode=HYBRID&skill=java&page=0&size=6&sort=NEWEST`

Herkese açık salt okunur uç, pano ile aynı izinli demo kayıtlarını kullanır. Canlı istek yapmaz. Yanıt önbelleğe alınmaz. Filtreler AND ile birleşir.

| Parametre | Sözleşme |
|---|---|
| q | En fazla 100 karakter. Başlık ve şirkette düz alt dize, teknolojide tam etiket. Türkçe büyük/küçük harf dönüşümü ardından ı ve i eşitlenir. % ve _ joker karakter değildir. |
| cityCode | 01–81 arası iki basamaklı il kodu |
| level | INTERN, NEW_GRAD, JUNIOR |
| employmentType | FULL_TIME, PART_TIME, INTERNSHIP |
| workMode | REMOTE, HYBRID, ONSITE |
| skill | En fazla 30 kez tekrarlanabilir. En fazla 80 karakterlik her etiket aynı kayıtta bulunmalıdır. |
| sort | NEWEST varsayılandır. İlk yayın ve UUID azalan sıradadır. OLDEST ikisini artan sıraya alır. TITLE normalize başlık artan, UUID azalan sıradadır. |
| page, size | Sayfa sıfırdan başlar ve en fazla 2147483647 olabilir. İki değer de 1–10 ASCII rakamından oluşur. İşaret, boş değer, ondalık, bilimsel gösterim ve yinelenen parametreler reddedilir. API varsayılan boyutu 20, arayüz 6, sınırlar 1–50. Aralık dışındaki pozitif sayfada dizi boş, toplamlar korunur. |

Yanıt örneği tek kayıtlık bir sonuç kümesini gösterir.

```json
{
  "items": [{
    "id": "9a94fa24-b99c-4708-9fcc-bf93eb124c60",
    "title": "Demo — Security Intern", "company": "Demo Fictional Studio 3",
    "cityCode": "35", "level": "INTERN", "employmentType": "INTERNSHIP", "workMode": "HYBRID",
    "skills": ["java", "sql"], "isDemo": true, "sourceCode": "DEMO_FEED",
    "firstPublishedAt": "2026-12-01T09:00:00Z", "lastSeenAt": "2026-12-02T09:00:00Z"
  }],
  "page": 0, "size": 6, "totalItems": 1, "totalPages": 1, "hasNext": false
}
```

Geçersiz, bilinmeyen veya skill dışında yinelenen parametreler 400 INVALID_FILTER üretir. Depolama erişimi kesilirse 503 SEARCH_UNAVAILABLE döner. Boş katalog 200 ve sıfır toplamla yanıtlanır. Şehir, seviye, istihdam türü ve çalışma biçimi null olabilir.

## M3.3 ilan detayı ve kaynak rehberi (uygulandı)

`GET /api/v1/jobs/{id}` açık ve görüntüleme izni olan demo ilanı için 200 döner. job alanı arama sonucundaki tek ilanla aynı biçimdedir. description ve requirements isteğe bağlı düz metinlerdir. sources listesi her uygun kaynak kaydının code, name ve lastSeenAt alanlarını içerir. Başvuru adresi ve son tarih gönderilmez. Geçersiz UUID, bulunamayan, kapanmış, süresi geçmiş ve izni kaldırılmış ilan için aynı 404 JOB_NOT_FOUND yanıtı kullanılır. Depolama hatasında 503 SEARCH_UNAVAILABLE döner.

`GET /api/v1/source-directory` 200 ve code, name, category, status, officialUrl, researchedAt alanlarından oluşan bir dizi döndürür. Kurum adı araması ve kategori seçimi küçük kayıt kümesi üzerinde tarayıcıda yapılır. BANK, DEFENSE, TECHNOLOGY, TECHNOPARK ve PUBLIC kategorileri gösterilir. Onaylı adres yoksa officialUrl null kalır. Durum entegrasyon iznini anlatır, ilan varlığını bildirmez. Depolama hatasında 503 DIRECTORY_UNAVAILABLE döner. Her iki uç da salt okunurdur ve başarı yanıtlarında Cache-Control: no-store kullanır.

## Takip (taslak)

 Takip öğesi job, status, updatedAt içerir. Bildirim öğesi id, jobId, score, createdAt, readAt içerir. Eşleşme nedenleri örneğin SKILL:java ve LEVEL:JUNIOR biçimindedir.

## Yazma örnekleri

### M4.2 kariyer profili

GET ve PUT /api/v1/me/profile yalnız oturum sahibine açıktır. İlk GET boş dizeler ve diziler döndürür, kayıt oluşturmaz. PUT tam değişimdir. Gönderilmeyen veya null alanlar temizlenir. Başarılı yanıt 200 ve normalleştirilmiş profil nesnesidir. PUT için X-CSRF-TOKEN gerekir. Geçersiz CSRF 403, kimlik doğrulama eksikliği 401, bilinmeyen alanlar (accountId dahil), yanlış tür veya sınır aşımı 400 döndürür.

```json
{"displayName":"Demo","title":"Yazılım geliştirici","summary":"","education":"BACHELOR","experience":"JUNIOR","skills":["java","sql"],"roles":["yazılım geliştirici"],"cities":["06","34"],"industries":["teknoloji"],"employmentTypes":["FULL_TIME"],"workModes":["HYBRID","REMOTE"]}
```

- displayName 80, title 120, summary 600 karakter. Metinler katalogdaki NFKC ve boşluk kurallarıyla işlenir.
- education için HIGH_SCHOOL, ASSOCIATE, BACHELOR, MASTER, DOCTORATE. experience için INTERN, NEW_GRAD, JUNIOR.
- skills en çok 30, roles ve industries ayrı ayrı 10 öğe. Her öğe en çok 80 karakterdir. Beceriler katalogdaki küçük harf kuralıyla, roller ve sektörler Türkçe küçük harfle tekilleştirilir.
- cities en çok 10 adet iki basamaklı il kodu (01–81). employmentTypes için FULL_TIME, PART_TIME, INTERNSHIP ve workModes için REMOTE, HYBRID, ONSITE kullanılır. Her biri en çok üç öğedir. Dizi sınırları tekilleştirmeden önce denetlenir.


## Hatalar

application/problem+json kullan. Örnek yanıt aşağıdadır.

```json
{"type":"about:blank","title":"Bad Request","status":400,"code":"INVALID_FILTER","fields":{"size":"MAX_50"},"requestId":"req-42"}
```

400 geçersiz alan, 401 oturum eksik veya yeniden giriş gerekli, 403 CSRF ya da yetki hatası, 404 bulunamayan veya başka üyeye ait nesne, 409 kapanmış ilan, 429 hız sınırı ve Retry-After, 503 geçici hizmet kesintisi. Beklenmeyen hata 500 döner. SQL, istisna ayrıntısı veya sağlayıcı yanıtını istemciye aktarma. Kaynak kesintisinde mevcut katalog erişilebiliyorsa 200 ve güncellik bilgisi döndür.

## M4.3 kaydedilen ilanlar

Tüm uçların öneki /api/v1. Sahiplik yalnız doğrulanmış Spring oturumundan gelir. Kimlik doğrulaması yoksa 401, yazma sırasında X-CSRF-TOKEN yoksa veya geçersizse 403 döner. Yanıtlar tarayıcı önbelleğinde saklanmaz. /saved-jobs HTML kabuğu kişisel veri içermez.

| Uç | Davranış |
|---|---|
| GET /me/saved-jobs | page varsayılan 0, aralık 0–100000. size varsayılan 10, aralık 1–50. sort NEWEST (varsayılan) veya OLDEST. Geçersiz değer 400. |
| GET /me/saved-jobs/status?ids=… | Virgülle ayrılmış 1–50 UUID için kullanıcının kaydettiği görünür ilan kimliklerinin dizisi. |
| PUT /me/saved-jobs/{id} | Gövde gerektirmez. Yeni ve önceden kaydedilmiş görünür ilan için 204. Bulunmayan veya erişilemeyen ilan için 404. |
| DELETE /me/saved-jobs/{id} | Yalnız oturum sahibinin kaydını kaldırır. Önceden kaldırılmış veya kaydedilmemiş UUID için de 204. |

Liste yanıtı items, page, size, totalItems, totalPages alanlarından oluşur. Her öğe katalog özeti job ve UTC kayıt zamanı savedAt içerir. Aynı tarihteki kayıtlar job.id ile sıralanır. Toplam ve sayfa aynı veritabanı anlık görüntüsünden okunur. Yalnız görünür ilanlar sayılır. Kaydetme başvuru veya takip işlemi başlatmaz.

## M4.4 kişisel takip

Manuel fırsatlar ve kaydedilmiş katalog ilanları aynı kayıt biçimini kullanır. Tüm yollar /api/v1/me/applications altında oturum gerektirir. Yazma isteklerinde X-CSRF-TOKEN zorunludur. Hesap ve geçmiş sahipliği sunucu oturumundan belirlenir.

| Yöntem ve alt yol | Sonuç |
|---|---|
| GET | 200, updatedAt sırasıyla items, kişisel durum sayıları counts ve demoCount |
| GET /seed/{jobId} | 200, yalnız hesap sahibinin kaydettiği açık ve izinli ilan için form başlangıç verisi |
| POST | 201, yeni kayıt. jobId gönderilirse uygunluk yeniden kontrol edilir ve demo zorunlu olur |
| GET /{id} | 200, record ve en yeni değişiklikten başlayan history |
| PUT /{id} | 200, tüm düzenlenebilir alanlar ve mevcut version ile güncelleme. Kaynak ve demo niteliği değişmez |
| PATCH /{id}/status | 200, yalnız status ve version alır. Hiçbir tarih türetilmez |
| DELETE /{id}?version=0 | 204, geçerli sürümle kayıt ve geçmiş silinir |

POST örneği

```json
{"company":"Demo Kurum","position":"Yazılım Geliştirici","status":"PLANNED","demo":true,"city":"Ankara","deadline":null,"appliedOn":null,"interviewOn":null,"officialUrl":null,"notes":null}
```

company 160 ve position 200 karaktere kadar zorunlu metinlerdir. city 80, notes 3000, officialUrl 2048 karakterle sınırlıdır. Bağlantı isteğe bağlıdır. HTTPS, alan adı ve kullanıcı bilgisi içermeme kuralları sunucuda denetlenir. Hedefin resmî veya erişilebilir olduğu doğrulanmaz. Sunucu ve arayüz hedefe otomatik istek göndermez.

Tarihler YYYY-MM-DD biçimindedir. appliedOn İstanbul gününe göre gelecekte olamaz. Her iki tarih girilmişse interviewOn, appliedOn öncesinde olamaz. Durum veya ilan geçerlilik süresi tarih alanlarını doldurmaz. PLANNED, APPLIED, INTERVIEW, OFFER, REJECTED ve WITHDRAWN arasında geçiş serbesttir.

Hatalı alanlar 400, eksik oturum 401, geçersiz CSRF 403, bulunmayan veya başkasına ait kayıt 404, eski sürüm veya yinelenen kayıt 409 döndürür. Çakışmada kaydı yeniden okuyun. Liste bu aşamada sayfalanmaz. Arama ve filtreler tarayıcıda çalışır.

## M5.3 — Kişisel takip ve takvim

Mevcut /api/v1/me/applications POST, PUT, liste ve ayrıntı yanıtlarında recruitment nesnesi kullanılır. company kurum, officialUrl doğrulanmamış duyuru adresi, deadline Türkiye takvimindeki son gündür. Diğer eski alan ve sürüm kuralları korunur. PUT içinde recruitment verilmezse ayrıntılar korunur, boş nesne verilirse temizlenir. Son günü kaldırmak için saati de temizleyin.

|Alanlar|Sözleşme|
|---|---|
|category|PUBLIC, BANK, DEFENSE, PRIVATE veya null|
|applicationUrl, quota|HTTPS, en çok 2048 karakter ve 1–1000000 arası kontenjan|
|employmentType, recruitmentType|100 ve 120 karakter|
|opensOn, examOn, deadlineTime|YYYY-MM-DD ve HH:mm. Saat için son gün gerekli. Açılış başvuru ve kapanıştan sonra olamaz.|
|kpssType, kpssYear, minimumScore|32 karakter, 2000–9999, 0–100. Bilinmeyenler null.|
|education, degrees, codes|250, 1000, 500 karakter. Kodlar metin olarak korunur.|
|requirements, documents|Ayrı ayrı 2000 karakter. Yalnız metin.|
|remindWeek, remindThree, remindOne|7, 3, 1 takvim günü. Seçilmeyen tercihler kapalı.|

GET /api/v1/me/notifications ve /unread yerel katalog kapalıyken de kişisel hatırlatmaları döndürür. catalogEnabled yalnızca Jobicy bölümünü kontrol eder. Hatırlatmalar için jobId boş, applicationId doludur. availability alanı DEADLINE, EXAM veya INTERVIEW, eventDate etkinlik günü, deadlineTime biliniyorsa kapanış saati, leadDays seçili farktır. demo bayrağı korunur. PUT /api/v1/me/notifications/{id}/read aynı oturum ve CSRF doğrulamasına tabidir. Henüz görünmeyen veya başka hesaba ait kimlik 404 döner. İlan tercihleri kişisel takvimden bağımsızdır.

## M5.4 — Profil karşılaştırması

GET ve PUT /api/v1/me/profile tam profil sözleşmesine degree (160), kpssType (32), kpssYear (dört basamak), kpssScore (0–100, virgül veya nokta, en çok 10 ondalık) metin alanları ile languageExams (10 × 80) ve qualificationCodes (10 × 32) dizileri eklenir. Bilinmeyen değerler boş metin veya dizidir. Puanın dönen ondalık ayracı noktadır. Kodlarda harf, rakam, nokta ve tire geçerlidir.

GET /api/v1/me/matches oturum gerektirir. İstemciden hesap kimliği almaz. Sonuç dizisinde id, source (JOBICY, MANUAL, DEMO), title, company, city, matching, missing, preferences, differences, satisfied, failed, verify ve relevant döner. JOBICY kimliği iş kaydını, diğerleri takip kaydını gösterir. missing profilde listelenmeyen terimlerdir. relevant bir ilişki sinyalidir, uygunluk kararı değildir. [Açıklama kuralları](MATCHING.md).

GET /api/v1/me/notifications yanıtında relevantOnly bulunur. PUT /api/v1/me/notifications/preferences için enabled zorunlu, relevantOnly isteğe bağlı boolean. Alan gönderilmezse önceki tercih korunur. Filtreyi değiştirmek başlangıcı sıfırlamaz. Tüm yazmalar CSRF korumalıdır.
