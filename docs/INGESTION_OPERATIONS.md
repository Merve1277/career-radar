# Veri toplama işletim kılavuzu

> **M5.1** — [M5.1 zamanlayıcı, istek kotası, hata kurtarma ve doğrulama](JOBICY_MONITORING.md). Önceki aşamalardaki tek seferlik pilotlardan bağımsızdır.

> **M5.0.2** — [M5.0.2 yerel Jobicy işletimi](LOCAL_LIVE_CATALOG.md) ayrı şemada tek seferlik ve zamanlayıcısızdır.

> [Jobicy yerel pilotu](JOBICY_PILOT.md) tamamlandı. Dört çağrı hakkı tükendi. Aşağıdaki hazırlık kararları pilot öncesine aittir. Yeni istek izni yoktur.

> **22 Aralık 2026 · M5.0** — [Güncel izin matrisi ve pilot sınırları](LIVE_SOURCE_READINESS.md) aşağıdaki erken planların önündedir. Canlı istek yetkisi yoktur. İlk pilot için öneri, ayrı onaydan sonra toplam en fazla üç çağrıdır. İki haftalık ölçüm sonraki bir değerlendirmedir.

M2.3 kapsamı iki yerel sentetik kaynak için zamanlama, PostgreSQL lease, kesinti kurtarma ve sınırlı yeniden denemedir. Jooble ve diğer gerçek kaynaklar kapalıdır. İlan arayüzü ve canlı HTTP akışları bu aşamada yoktur.

## Güvenli yerel başlangıç

Normal Compose başlangıcı otomatik veri toplamayı etkinleştirmez. Bir defalık sentetik yükleme için M2.1 komutu kullanılabilir. Zamanlanmış sentetik çalışmaları açıkça etkinleştirmek için depo kökünde:

```sh
CAREERRADAR_INGESTION_SCHEDULER_ENABLED=true docker compose up -d --build --wait
```

Global ayar false iken Scheduler bean'i oluşturulmaz. V5 yalnızca DEMO_JSON ve DEMO_FEED için scheduled_enabled=true ayarlar. Çalıştırmadan önce kayıt defterindeki enabled, VERIFIED ve dahili sentetik izin koşulları ile adaptörün supportsScheduledIngestion yeteneği doğrulanır. JobSearchAdapter olan Jooble bu akışa dahil değildir. Diğer kaynaklar için scheduled_enabled=true veritabanı kısıtıyla reddedilir.

## Yapılandırma

Compose aşağıdaki environment variable değerlerini backend'e aktarır. Yerel Java çalıştırmada doğrudan ortam değişkeni olarak kullanılabilir. Birden çok instance aynı süre/bütçe yapılandırmasını kullanmalıdır.

| Değişken | Varsayılan | Anlam |
|---|---|---|
| CAREERRADAR_INGESTION_SCHEDULER_ENABLED | false | Otomatik taramayı açıkça etkinleştirir |
| CAREERRADAR_INGESTION_SCHEDULER_POLL_MS | 60000 | Tick sonundan sonraki bekleme süresi |
| CAREERRADAR_INGESTION_SCHEDULER_INITIAL_DELAY_MS | 60000 | İlk tick gecikmesi |
| CAREERRADAR_INGESTION_LEASE_DURATION | PT60S | PostgreSQL saatiyle lease süresi |
| CAREERRADAR_INGESTION_MAX_RETRIES | 2 | Sayfa başına ek deneme (0–3) |
| CAREERRADAR_INGESTION_BASE_BACKOFF | PT0.25S | Başlangıç retry gecikmesi |
| CAREERRADAR_INGESTION_MAX_BACKOFF | PT10S | Retry gecikmesinin üst sınırı |
| CAREERRADAR_INGESTION_DAILY_ATTEMPT_BUDGET | 1000 | Sentetik snapshot kaynak başına günlük adapter çağrı bütçesi |

Lease süresi 2 saniye ile 15 dakika arasında olmalı ve maksimum backoff süresinden en az bir saniye daha uzun olmalıdır. Backoff üst sınırı en fazla bir dakika olabilir. Günlük bütçe 1–10000 aralığındadır. Bunlar sentetik adaptör için yerel güvenlik sınırlarıdır. Jooble için M2.2'deki sağlayıcıya özel 80 istek/gün bütçesi ve yetki engeli ayrı kalır.

Kaynak aralığı sources.interval_minutes alanındadır (varsayılan 360 dakika). Örneğin yalnız izinli sentetik kaynak için aralığı değiştirmek:

```sql
UPDATE sources SET interval_minutes = 15
WHERE code = 'DEMO_JSON' AND is_demo AND status = 'VERIFIED'
  AND scheduled_enabled AND permission_ref = 'internal-synthetic-fixture';
```

Bu değişiklik sonraki tamamlanan çalışmada hesaplanacak next_run_at değerine yansır. Sırları içermeyen SQL örneklerini yalnız yerel veritabanı üzerinde kullanın.

## Kilit, tekrar ve güvenli kurtarma

- PostgreSQL clock_timestamp() otoritatif zamandır. State satırı FOR UPDATE ile kilitlenir. Lease token çalışma UUID'sidir. Aynı kaynağa ikinci eşzamanlı tetikleme sahiplik alamaz. Manuel toplama için due zamanı zorunlu değildir fakat aktif lease, erişim engeli ve bütçe kuralları geçerlidir.
- Kaynak taraması ve adapter çağrısı katalog transaction'ı dışında yapılır. Lease her deneme ve alınan geçerli sayfa sonrasında yenilenir. Retry beklemesinden önce de yenilenir. Süre dolduğunda eski token tekrar kullanılamaz. Katalog yazma ve sonuç durumunun aynı transaction içinde tamamlanması sırasında sahiplik yeniden kontrol edilir.
- Aktif olmayan lease'ler sonraki scheduler tick'inde veya aynı kaynağa yeni claim geldiğinde kurtarılır. RUNNING satırı FAILED/LEASE_EXPIRED olur, süre ve kaydedilmiş deneme/fetched sayaçları korunur. Eski worker dönerse LEASE_LOST ile reddedilir. Katalog transaction'ı yarıda kesilirse PostgreSQL geri alır. V2-V4 döneminden V5'e geçerken eski worker'ları önce durdurun. V5 eski sahipsiz RUNNING satırlarını FAILED/INTERRUPTED yapar.
- Bir adapter çağrısı lease süresinden uzun sürerse eski işlem fiziksel olarak henüz dönmemiş olabilir. Yeni sahip işlem yapabilse de eski token katalog yazamaz veya yeni sahibin sonucunu değiştiremez. Gelecekteki ağ adapter'ları en uzun toplam çağrı süresini lease süresinden kısa tutmalıdır. Bu sürümde sadece hızlı yerel fixture adapter'ları zamanlanır.
- TIMEOUT, NETWORK_FAILURE ve UPSTREAM_UNAVAILABLE hataları için sayfa başına maksimum iki ek deneme yapılır. Gecikme üstel artar, pozitif rastgele jitter eklenir ve üst sınır aşılmaz. FETCH_FAILED gibi sınıflandırılmamış hatalar otomatik retry almaz.
- Adapter, geçerli Retry-After başlığını absolute retryAt olarak IngestionException içinde iletebilir. Geçici hata için kısa bekleme backoff değerinden düşük olamaz. Üst sınırı aşan bekleme aynı çalışma içinde uyutulmaz; gelecekteki türetilecek çalışma zamanı ve blocked_until saklanır. RATE_LIMITED için aynı run içinde tekrar yapılmaz. Başlık yoksa en az sonraki UTC gün başlangıcı beklenir. Jooble'ın mevcut HTTP başlığı ayrıştırma ve kendi kotası korunur.
- Her fiili adapter denemesinden önce UTC gün bütçesi atomik olarak rezerve edilir. Başarısız ve retry denemeleri de sayılır. Sayaç gün değişiminde sıfırlanır. Bütçe dolduğunda QUOTA_EXHAUSTED kaydedilir ve yeni çağrı durur. Gelecekteki canlı adaptör, genel güvenlik bütçesine ek olarak sağlayıcıya özel yetkili kota katmanını kullanmalıdır.
- ACCESS_DENIED kaynağı kalıcı durdurur. Tekrar deneme yapılmaz; diğer tick'ler de kaynağı atlar. Yetki/izin incelemesi ve operatör onayı olmadan engel kaldırılmaz.
- Eksik veya reddedilmiş sayfa tam liste olarak kabul edilmez. Başarılı snapshot hariç kayıp ilan sayacı artmaz. İzin iptali, erişim reddi veya kesintide toplanmış ama henüz yazılmamış sonuçlar atılır. Tekrar çalıştırma mevcut ilan kimliklerini korur.

## Operasyonel izleme

Spring Boot console logstash JSON biçimi kullanılır. Ingestion completed, Ingestion page retry ve Interrupted ingestion recovered olayları runId, sourceCode veya sourceId, status, durationMs, fetched, accepted, rejected, processed, attempts, retries, delayMs ve errorCode gibi ilgili güvenli alanları içerir. Ham kayıt, URL, token, arama metni, provider payload veya exception cause eklenmez.

```sh
docker compose logs --tail=100 backend
```

Yerel PostgreSQL oturumunda aşağıdaki salt okunur sorgularla çalışma ve lease durumunu kontrol edebilirsiniz.

```sql
SELECT s.code, r.id, r.status, r.started_at, r.finished_at, r.duration_ms,
       r.fetched_count, r.accepted_count + r.rejected_count AS processed_count,
       r.rejected_count, r.attempt_count, r.retry_count, r.error_code
FROM ingestion_runs r JOIN sources s ON s.id = r.source_id
ORDER BY r.started_at DESC LIMIT 30;

SELECT s.code, s.scheduled_enabled, st.next_run_at, st.lease_until,
       st.blocked_until, st.access_denied, st.utc_date, st.attempt_count
FROM ingestion_source_state st JOIN sources s ON s.id = st.source_id
ORDER BY s.code;
```

RUNNING çalışmanın deadline'ı geçmişse scheduler açıkken kurtarma beklenir; kapalıysa sonraki yetkili manuel tetikleme kurtarır. Sağlıklı lease satırını veya geçmişi elle silmeyin. İzin reddi sonrasında otomatik yeniden giriş yapılmaz. Yetkiyi tekrar doğrulayan operatör, yalnız güvenli sentetik kaynak ve aktif lease yokken access_denied durumunu kaldırabilir:

```sql
UPDATE ingestion_source_state st SET access_denied = FALSE
FROM sources s
WHERE st.source_id = s.id AND s.code = 'DEMO_JSON'
  AND s.is_demo AND s.enabled AND s.status = 'VERIFIED'
  AND s.permission_ref = 'internal-synthetic-fixture'
  AND st.lease_token IS NULL;
```

Bu komut rate-limit engelini veya günlük bütçeyi sıfırlamaz. Jooble erişim engeli ayrı tablodadır ve bu prosedürle değişmez. Gerçek sağlayıcı izinleri henüz doğrulanmadığı için gerçek kaynakların scheduling ayarlarını değiştirmeyin.

## Durdurma

```sh
CAREERRADAR_INGESTION_SCHEDULER_ENABLED=false docker compose up -d --wait
```

Sonraki başlangıçta varsayılan false korunur. Çalışma anında tek tek sentetik kaynakları kapatmak için scheduled_enabled=false kullanılabilir. Mevcut lease sırasında izin kapısı yeniden denetlenir; iptal edilen snapshot uygulanmaz.
