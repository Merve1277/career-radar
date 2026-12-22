# M5.0.2 · Yerel gerçek ilan kataloğu

23 Aralık 2026 · [Jobicy sözleşmesi](https://jobicy.com/jobs-rss-feed) · [İlk pilot](JOBICY_PILOT.md)

## Kapsam ve sonuç

Spring RestClient üzerinden ücretsiz ve anahtarsız üç GET çağrısı yapıldı. Türkiye saatiyle 22 Aralık 23.59.51 konum sözlüğü, 23 Aralık 00.00.53 Türkiye teknoloji araması ve 00.01.54 toplu durum kontrolü. Yanıtların tümü HTTP 200. İlan üst sınırı 20, işlenen 12, geçersiz 0, mükerrer 0. Bu çalışma tamamlandı. Kullanılmayan dördüncü istek yeni çalışma izni sağlamaz.

Durum kontrolünde 12 aktif, sıfır kapalı ve sıfır bilinmeyen ilan vardı. Türkiye açıkça belirtilen 1, dünya geneli 5, Türkiye uygunluğu teyit edilemeyen 6 kayıt. Bu sayılar anlık gözlemdir. Jobicy durum servisi önbellek kullanabilir. verifiedAt durum yanıtının yerelde alındığı zamandır. İşverenin doğrulama tarihi veya çalışmaya uygunluk garantisi sayılmaz. Konum sınıflandırması belirli İngilizce kısıtlama kalıplarına karşı temkinlidir, tüm ifadeleri çözümlemez. Uygunluğu teyitsiz kayıtlar ayrıca etiketlenir.

## Kurulum ve işletim

Uygulama kendiliğinden Jobicy ağına bağlanmaz. Varsayılan profil demo gösterir. Sadece local-live profili ve server.address=127.0.0.1 birlikte gerçek okumayı ve yerel aktarımı açar. Jobicy kaynak kaydının enabled ve scheduled_enabled alanları kapalıdır. Bu izin yalnız özel yerel aktarım içindir. Jooble, bildirim ve üretim dağıtımı kapalıdır.

README'deki yerel PostgreSQL değişkenlerini ve ayrı bir geliştirme şemasını kullan. DB_URL sonuna ?currentSchema=local_jobicy_502 ekle. Backend dizininde aşağıdaki komut mevcut kataloğu okur.

```sh
./mvnw spring-boot:run -Dspring-boot.run.profiles=local-live -Dspring-boot.run.arguments="--server.port=8185 --spring.flyway.default-schema=local_jobicy_502 --spring.flyway.schemas=local_jobicy_502"
```

Kaydedilenler ve takip için ayrıca README'deki local-oidc profilini ve yerel Keycloak kurulumunu kullan. Frontend dizininde BACKEND_URL=http://127.0.0.1:8185 npm run dev çalıştır. İçerik yüklemek için yalnız güvenilen, izinli ve depo dışında korunan JobicyCapture çıktısını --jobicy-file seçeneğiyle belirt. Önceden yüklenmiş veriyi görüntülemek için dosya gerekmez. Tekrar yüklemede aynı kimlikler korunur. Yerel demo verisi istenirse yalnız boş geliştirme şemasında bir kerelik demo-run kullan.

JobicyCapture test sınıfı otomatik pakette çalışmaz. Yeni çalıştırma ayrı izin gerektirir. Manuel giriş noktası --local-jobicy ve boş, erişimi sınırlandırılmış dizin bekler. Başlangıç işareti aynı dizinde yeniden başlatmayı engeller. Kota dağıtık değildir. HTTP hatası veya 429 sonrasında çalışmayı durdur ve Retry-After süresine uy. Yeni aktarım yapılıncaya kadar saklanan durumlar eskiyebilir. Yedi günlük listeden düşen bir kayıt otomatik olarak kapatılmaz. Yeni aramanın dışında kalan eski kimliklere sürekli durum denetimi uygulanmaz.

## Doğrulama

PostgreSQL tekrar aktarımında 12 kimlik değişmedi. Sentetik Keycloak hesabıyla Türkiye etiketli EverAI ilanı kaydedildi ve PLANNED kaydı açıldı. Başvuru tarihi boş kaldı. Gerçek başvuru gönderilmedi. Aktif, bilinmeyen ve kapalı durumlar arasındaki geçişler ile sahiplik yalıtımı çevrimdışı test verisiyle sınandı.
