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

Her modül kendi tablolarına yazar. Diğer modüller yalnızca açık servisleri çağırır. Web katmanı persistence nesnesi döndürmez. Spring Data JPA ve Flyway ile başla. Akışlarda ağ çağrısını veritabanı işlemi dışında tut.

## Kaynak kabulü ve toplama

19 Aralık 2026 kaynak araştırmasında yeniden yayın izni doğrulanmış canlı kaynak bulunmadı. [Kaynak entegrasyon planı](SOURCE_INTEGRATION_PLAN.md) canlı adaptörlerin onay kapısını ve dönüşümlerini tanımlar. Her kaynak varsayılan olarak kapalıdır. Etkinleştirmeden önce API veya feed sahibi, izin kanıtı, izinli alanlar, gösterim ve atıf koşulları, saklama süresi, kota, silme yükümlülüğü ve yeniden inceleme tarihini kaydet. Erişilebilirlik tek başına izin değildir. Süresi dolan veya iptal edilen kaynağı durdur, gösterimden çıkar ve gerektiğinde verisini sil. Oturum çerezi devralma, CAPTCHA aşma veya izinsiz tarama yok.

JobSourceAdapter.fetch(cursor, limit) bir sayfa kayıt, nextCursor ve tamamlanma bilgisi döndürür. Her kayıt externalId, title, company, location, level, workMode, skills, applyUrl, postedAt ve varsa expiresAt taşır. Sağlayıcıya özel alanları adaptör dönüştürür. İlk iki adaptör sentetik JSON ve sentetik feed okur. Canlı bağlantı ayrı yapılandırılır. Yalnızca onaylı HTTPS hedeflerine çık, yönlendirmeleri kapat, yanıt boyutunu sınırla. HTML yerine düz metin göster.

1. Spring Scheduler her dakika zamanı gelen kaynakları bulur. Varsayılan aralık altı saat, sağlayıcı sınırı önceliklidir. Kaynak satırını atomik olarak süreli kilitle. Kilidi yenile ve yazarken sahiplik belirtecini kontrol et. Süresi dolan çalışmayı başarısız işaretle.
2. Zamanlanmış katalog taraması yalnızca küçük, tam liste sunan kaynakları destekler. Sayfaları sırayla al. Bağlantı için 5, yanıt için 20 saniye sınırı koy. Ağ ve 5xx hatalarında gecikmeyi artırarak en fazla iki tekrar yap. 429 için Retry-After süresini bekle. 401/403 durumunda kaynağı durdur ve işletmeciye bildir.
3. Geçerli kayıtları kısa işlemlerle güncelle. Hatalı kayıtların yalnızca nedenini ve sayısını kaydet. Tekrarlanan imleç, eksik sayfa, geçersiz kayıt veya beklenmedik boş liste varsa çalışmayı eksik say. Sonraki çalışmayı baştan başlat. Eksik taramada kayıp ilan sayacını artırma.
4. Açık kapanış veya süre sonu kaynağı pasif yapar. Aksi halde iki ardışık başarılı tam taramada bulunmayan kayıt pasif olur. Son başarı iki aralığı aşarsa güncellik uyarısı göster. Yalnızca gösterim izni süren aktif kayıtları listele.

## Arama tabanlı kaynak ve kişisel takip

Jooble gibi arama API'leri için ingestion modülünde ayrı canlı sorgu arayüzü kullan. Web katmanı izinli arama sonuçlarını katalogdan ayrı kaynak görünümünde sunar. Sunucu tarafında günlük kota sayacı, kısa zaman aşımı ve gizli URL path maskelemesi uygulanır. Sorgu sonuçlarından ilan kapanışı çıkarılmaz. İzinli saklama koşulları belirlenene kadar yanıtlar kalıcı kataloğa yazılmaz. Remotive için tam snapshot taraması ancak saklama ve gösterim izni doğrulanınca etkinleşir. Kaynak rehberi uygulamada yapılandırılmış kurum adı, kategori ve resmi URL içerir. Tracking modülü kullanıcı tarafından elle eklenen ilan bağlantılarını ayrı sahiplik sınırı içinde yönetir. URL otomatik çekilmez. Bu kayıtlar katalog, eşleşme ve bildirim işlerine dahil edilmez.

## Tekilleştirme

Önce (sourceId, externalId) ile aynı kaydı güncelle. Kaynaklar arasında yalnızca aynı ortamda, aynı normalize şirket ve aynı ilana özgü kalıcı başvuru URL’si varsa birleştir. URL’de host adını küçült, yalnızca bilinen izleme parametrelerini çıkar, ilan kimliği taşıyan parametreleri koru. Genel kariyer bağlantısı veya belirsiz anahtarda ayrı tut. Şirket ve başlıkta Unicode normalizasyonu, Türkçe harf dönüşümü ve boşluk sadeleştirmesi uygula. Benzer başlık tek başına yeterli değildir.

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
