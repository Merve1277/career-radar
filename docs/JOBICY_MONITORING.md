# M5.1 · Yerel ilan izleme

23 Aralık 2026. [Jobicy API ve Fair use](https://jobicy.com/jobs-rss-feed) incelendi. Ücretsiz Jobicy ilan bağlantısı ve atıf korunur. Kapalı veya süresi geçen ilan aktif gösterilmez. Sayfadan düşme kapanış değildir. Kullanıcı verileri Jobicy'ye gönderilmez. Ücretli erişim, Jooble, Himalayas, e-posta ve genel yayın kapalıdır.

## Yerel olarak etkinleştirme

Varsayılan kapalıdır. Yalnız local-live profili, 127.0.0.1 bağlaması ve açıkça etkinleştirilmiş Jobicy ayarı birlikte çalışır. Kaynak kaydı VERIFIED ve jobicy-local-review olmalıdır. Genel demo zamanlayıcısını açma. Eşitleme özel Jobicy yolunu kullanır. Kaynakta genel snapshot veya demo zamanlama yetkisi verilmez.

Aşağıdaki komut gerçek ağ trafiği başlatır. Yeni canlı çalışma için yetkiyi ve koşulları yeniden kontrol et. README'deki PostgreSQL değişkenleri, ayrı şema ve yerel OIDC kurulumu hazırken backend dizininden çalıştır. Daha önce kullanılan geçici aktarım dosyasını tekrar verme.

```sh
export DB_URL="jdbc:postgresql://localhost:${DB_PORT}/${DB_NAME}?currentSchema=local_jobicy_502"
export CAREERRADAR_JOBICY_ENABLED=true
export CAREERRADAR_JOBICY_INTERVALMINUTES=360
export CAREERRADAR_JOBICY_DAILYBUDGET=12
./mvnw spring-boot:run -Dspring-boot.run.profiles=local-live,local-oidc \
  -Dspring-boot.run.jvmArguments="-Djdk.httpclient.disableRetryConnect=true" \
  -Dspring-boot.run.arguments="--server.port=8185 --spring.config.additional-location=file:../dev/oidc/ --spring.flyway.default-schema=local_jobicy_502 --spring.flyway.schemas=local_jobicy_502"
```

Frontend dizininde `BACKEND_URL=http://127.0.0.1:8185 npm run dev` kullan. Durdurmak için süreci kapat, CAREERRADAR_JOBICY_ENABLED=false ile yeniden başlat. Zamanlayıcı kapalıyken kayıtlar ve son kontrol tarihi korunur, planlanan çalışma gösterilmez. Bildirim tercihi zamanlayıcıyı açmaz.

## Sınırlar ve kurtarma

- Varsayılan dönem 360 dakika, izin verilen aralık 60–10080 dakika. UTC gününde 12 istek varsayılan, yapılandırma 3–72. Bir turun tamamına yetecek üç hak olmadan yeni istek yapılmaz. Her deneme HTTP öncesinde PostgreSQL'e yazılır. Aynı veritabanı ve şema içindeki işçiler kotayı ve kilidi paylaşır. Farklı şemalar veya makineler için ortak IP kotası yoktur.
- Konum sözlüğü, Türkiye filtresiyle tek sayfa (en çok 20 teknoloji ilanı), tek toplu durum sorgusu (en çok 100 kimlik). Doğrulanacak kayıt yoksa son istek atlanır. Jobicy 30 istek/sn/IP sınırına karşı en az 61 saniye ara verilir. Saatin ilk dakikasında yeni tur başlatılmaz. Bir turda yalnızca bir sayfa alınır.
- Sonuçlar ve en uzun süredir kontrol edilmemiş kayıtlar birlikte sorgulanır. Kontrol edilmeyenler korunur. Eksik durum UNKNOWN, açıkça kapalı CLOSED, doğrulanmış ACTIVE olur. 100 kimliğin üzerindeki katalog birden çok tur gerektirir. Durum yanıtı sağlayıcı önbelleğinden gelebilir.
- Üç dakikalık PostgreSQL kilidi istek başına yenilenir. Ağ beklemesi sırasında işlem açık tutulmaz. Sahiplik, yayın ve geçmiş yazımından önce kontrol edilir. Çöken çalışmanın süresi dolunca bir sonraki taramada FAILED olarak kurtarılır. Aynı turda anlık tekrar yoktur. Geçici hatalarda ilk iki bekleme yaklaşık bir ve iki saattir, sonra normal dönem kullanılır. 429 için Retry-After veya sonraki UTC günü ve normal dönemden daha geç olanı seçilir. 401/403 otomasyonu durdurur. Erişim izni araştırılmadan engeli kaldırma.
- Pano son başarılı katalog aktarımını ve son turun sayaçlarını gösterir. Güncellik son aktarımın yapılandırılmış dönemden eski olup olmadığıdır. Tek tek ilanların son kontrol zamanı farklı olabilir. Sonraki çalışma zamanı en erken planlanan andır. Dakikalık tarama ve kota bunu geciktirebilir.
- Bildirimler varsayılan kapalıdır. Hesap tercihinin açıldığı andan sonra yayımlanan, ilk defa yapılan zamanlanmış aktarımda aktif doğrulanan ve süresi geçmemiş gerçek ilanlar hesaba bir kez eklenir. Başlangıçta belirsiz olan bir ilanın daha sonra aktifleşmesi yeni bildirim üretmez. Yeniden açma eski kayıtları geriye dönük göndermez. Tercihi kapatmak geçmişi silmez. Her yeni geçerli ilan kapsamdadır, kişiselleştirilmiş eşleşme yoktur.

## Kontrollü canlı doğrulama

23 Aralık 2026 Türkiye saatiyle 00.18.27–00.20.31. Tek tetikleme, üç istek, 20 ilan tavanı. PostgreSQL SUCCESS kaydında 12 alınan, 12 kabul edilen, 12 aktif, 0 yeni, 0 güncellenen, 0 kapalı ve 0 bilinmeyen ilan. Bir sonraki uygun zaman 06.20.31 olarak hesaplandı. Deneme süreci kapatıldı ve önizleme otomasyon kapalı başlatıldı. Gerçek yeni ilan veya kapanış gözlenmedi.

Aşağıdaki sorgu özel yerel şemada canlı çalışma kanıtını getirir.

```sql
SELECT started_at, finished_at, r.status, r.attempt_count, fetched_count, accepted_count,
       discovered_count, updated_count, active_count, closed_count, unknown_count, t.next_run_at
FROM ingestion_runs r JOIN sources s ON s.id=r.source_id
JOIN ingestion_source_state t ON t.source_id=s.id
WHERE s.code='JOBICY' ORDER BY r.started_at DESC LIMIT 5;
```

## M5.2 kapsamında sınırlı sayfalama

[Jobicy sözleşmesi](https://jobicy.com/jobs-rss-feed) devam anahtarını 24 saatle sınırlar. İlk sayfa varsayılan altı saatlik yerini korur. Türkiye konumu başarılı doğrulama sonrasında aynı süreçte 23 saat önbellekte kalır. Yeniden başlatmada tekrar doğrulanır.

Günün kalan ilk sayfa turları için üçer istek ayrıldıktan sonra üç istek daha varsa beş dakika sonra tek ek tur planlanır. V15 normal tur zamanını jobicy_head_at alanında korur. Devam için yerel üst sınır 30 dakika. UTC gün değişimi, yaklaşan ana tur veya süre aşımında ilk sayfa tercih edilir. Ek tur sonrası engelleme süresine uyulur. Her tur en fazla 20 ilan ve üç istek kullanır. Varsayılan 12 istek/gün, 61 saniye ara ve toplu durum kontrolü değişmez. İkinci sayfa garanti edilmez, üçüncü sayfa okunmaz. Görünmeme kapanış değildir.

### M5.4 kontrolü · 23 Aralık 2026

[Sağlayıcının API belgesi](https://jobicy.com/jobs-rss-feed) ortak IP başına saniyede 30 istek, önbellekleme, 429 yanıtında Retry-After ve ilk sorgudan itibaren 24 saatlik imleç süresi belirtiyor. Yerel 61 saniye aralık, varsayılan günlük 12 istek, tur başına en fazla üç istek ve 30 dakikalık devam sınırı korundu. Eşleştirme ek HTTP isteği üretmez. Yeni canlı çalışma başlatılmadı. Bu kontrol dağıtım veya ek kullanım izni değildir.
