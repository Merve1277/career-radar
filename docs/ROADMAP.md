# Uygulama yol haritası

> **M5.4** — Kişiselleştirilmiş karşılaştırma mevcut kaynaklarla çalışır. İlave kaynaklar için ayrı izin gerekir.

> **M5.0.2** — [M5.0.2 yerel Jobicy kataloğu](LOCAL_LIVE_CATALOG.md) uygulandı. Genel yayın ve otomatik takip ayrıca onay gerektirir.

Her aşama tek geliştiricinin bağımsız doğrulayabileceği bir teslimdir. Süre tahminleri yerine çıkış ölçütleri kullanılır. İlk aşama kullanıcı onayından sonra başlar.

## M1 — Tekrarlanabilir geliştirme ortamı

Java ve Spring Boot için uyumlu desteklenen sürümleri seç ve sabitle. Maven Wrapper, React/TypeScript/Tailwind, PostgreSQL, Flyway, Docker Compose ve CI kur. Ürün özelliği ekleme.

**Kabul** — Temiz kopyada belgelenmiş tek komutla ortam açılır. Arayüz yüklenir. Readiness veritabanı bağlıyken 200, bağlantı kesildiğinde 503 döner. İkinci açılışta migration tekrarlanmaz. CI derleme, tip kontrolü ve temel testleri geçirir. Gerçek API anahtarları yalnız backend environment variable üzerinden sağlanır; repo, imaj, frontend, log ve rapora sızmaz.

## M2 — Sentetik katalog ve veri toplama

**M2.1 — Katalog ve sentetik ingestion temeli.** Job/JobListing/JobSource modelleri, PostgreSQL JDBC repository'leri, V2/V3 migration, kaynak registry, adaptör sözleşmesi, iki sentetik fixture, elle/opt-in başlatılan snapshot ingestion, normalizasyon, tekilleştirme, run geçmişi ve hata kodları.

**M2.2 — Jooble Türkiye adaptörü.** Resmi POST sözleşmesi, typed DTO, bellek içi normalize arama sonucu, varsayılan kapalı izin kapısı, güvenli transport, timeout, kalıcı kota/erişim engeli ve loopback HTTP testleri. Zamanlama ve dayanıklılık M2.3 kapsamındadır. Canlı API erişimi ancak kaynak izinleri doğrulandıktan sonra ele alınır.

**M2.3 — Zamanlama ve dayanıklılık.** Varsayılan kapalı Spring Scheduler, izinli sentetik kaynaklar, PostgreSQL lease/fencing ve kesinti kurtarma, sınırlı üstel retry/jitter, kalıcı UTC attempt bütçesi, Retry-After gecikmesi, durum/süre/sayaç geçmişi ve JSON operasyon günlükleri. Gerçek API istekleri bu teslimde kapalı kalır. [İşletim kılavuzu](INGESTION_OPERATIONS.md) yapılandırma ve güvenli müdahale kurallarını içerir.

M2 genelinde katalog şemasını, iki yerel adaptör örneğini, zamanlayıcıyı ve tekilleştirmeyi kur. Bu sırada [kaynak entegrasyon planındaki](SOURCE_INTEGRATION_PLAN.md) izin ve pilot kriterlerini uygula. Güncel öncelikler M5.0 matrisindedir. Anahtar ve izin teyidi sonrasında ilk izinli API pilotunu başlat. Bekleme sırasında sentetik fixture testleri bağımsız ilerleyebilir. Jooble sonuçları tam katalog kabul edilmez; sorguda görünmeme kapanışa yol açmaz.

**Kabul** — Gerçek izole PostgreSQL test veritabanı üzerinde her biri 10 kayıt içeren iki kaynakta üç ortak ilan 17 sonuç verir. İkinci tarama sayıyı değiştirmez. Farklı başvuru kimlikleri korunur. İki eşzamanlı tetiklemeden biri kilidi alır. Eksik sayfa ilan kapatmaz. Tam liste kaynaklarında iki başarılı taramada kaybolan kayıt pasifleşir. Jooble sorgusunda görünmeme ilanı kapatmaz. M2.1’de sentetik hata kodları (RATE_LIMITED, ACCESS_DENIED, TIMEOUT) üzerinden güvenli çalışma sonucu test edilir. M2.2’de sahte HTTP sunucusuyla gerçek HTTP 429, 403, başarı, boş/bozuk yanıt, ağ hatası ve zaman aşımı doğrulanır. M2.3 otomatik retry sınırını, kota tükenmesini, süre dolması sonrası eski worker’ın yazamamasını, kesinti kurtarmayı ve gerçek Spring Scheduler çalışmasını sentetik testlerle doğrular.

## M3 — Arama ve detay

**M3.1 — Uygulama düzeni ve genel bakış.** Açılış sayfasından erişilen /dashboard, duyarlı navigasyon, izinli demo kataloğunun istatistikleri, en yeni beş ilan ve kaynak izinleri. Salt okunur GET /api/v1/dashboard kullanılır. Boş, yükleniyor ve hata durumları ayrı gösterilir. Aşağıdaki arama, filtre, detay ve canlı veri hedefleri M3.1 kapsamı dışındadır.

**M3.2 — İlan keşfi ve filtreleme.** /jobs ve GET /api/v1/jobs üzerinden izinli demo ilanlarında başlık, şirket ve teknoloji araması, dört birleşik filtre, sıralama ve URL ile korunabilen sayfalama. V6 sentetik rol seviyelerini düzeltir. İlan detayı, kullanıcı hesabı, başvuru takibi ve canlı entegrasyonlar kapsam dışındadır.

**M3.3 — İlan detayı ve kurum rehberi.** /jobs/{id} kaynak atıflarını ve mevcut ilan alanlarını gösterir. Panoya veya filtrelenmiş sonuçlara geri dönülebilir. /sources üzerinde resmi kurumlar ad ve kategoriyle aranır. Doğrulanmamış kariyer kanallarına bağlantı verilmez. Demo başvuruları, canlı kaynaklar ve kişisel işlemler kapalıdır.

**M3.4 — Kalite doğrulaması.** 20 Aralık 2026 tarihinde demo akışları, hata kurtarma, erişilebilirlik, kaynak bağlantıları ve büyük sentetik katalog doğrulandı. [Sonuçlar ve sınırlar](M3_QA.md) kayıt altındadır. M3 demo kapsamı incelemeye hazırdır. Canlı erişim izni verilmedi. M4 kapsamı aşağıda aşamalara ayrılmıştır.

**Aşama hedefi** — Herkese açık API ve Türkçe arayüzü bağla. Resmi kaynak rehberini kategori bazında sun. İzin alınan en az bir canlı API için kaynak atfı, bağlantı, kota kontrolü, izinli saklama ve anonim erişim uygula. İzin yoksa açıkça belirtilmiş demo modu kullan. API örneklerini sözleşme testlerine dönüştür.

**Kabul** — Tarayıcı testinde İzmir, hibrit ve staj filtreleri doğru kayıtları döndürür. İstanbul, İzmir ve ı harfi için arama testleri geçer. Boş sonuç ve servis hatası farklı görünür. Demo etiketi liste ve detayda görünür, dış başvuru kapalıdır. Akış klavyeyle ve 360 piksel genişlikte tamamlanır.

## M4 — Hesap ve takip

**M4.1 — Kimlik ve hesap temeli.** Yerel Keycloak, Spring Security OIDC, sunucu oturumu, V8 hesap kaydı, giriş ve çıkış, oturum bilgisi, korumalı hesap ucu ve erişilebilir giriş ekranı. [Karar ve güvenlik sınırları](AUTHENTICATION.md). M3 sınırlamaları korunur. Profil, kaydetme, başvuru takibi, hesap silme ve üretim sağlayıcısı bu teslimde yoktur.

**M4.2 — Kariyer profili.** V9 ile hesap başına kalıcı profil, oturum sahibine özel GET ve PUT, isteğe bağlı 11 alan, çoklu tercihler, doğrulama, değişiklik uyarısı ve vazgeçme. Jooble ve diğer canlı kaynaklar kapalıdır. CV yükleme, yapay zekâ eşleştirmesi, ilan kaydetme ve başvuru takibi kapsam dışındadır.

**M4.3 — Kaydedilen ilanlar.** V10 ile hesap ve ilan ilişkisi, oturuma özel liste ve toplu durum sorgusu, tekrarlanabilir kaydetme ve kaldırma, tarih sıralaması ve sayfalama. Başvuru durumu tutulmaz. Kapanan ilanların kayıtları saklanır ancak içerikleri listede sunulmaz.

**M4.4 — Kişisel başvuru takibi.** V11, manuel ve kayıtlı ilan takibi, altı durum, zamanlı geçmiş, sürüm denetimi, yaklaşan tarihler, kişisel istatistikler, pano ve liste. Kullanıcı işlemleri yalnız takip kaydını değiştirir. Harici başvuru gönderilmez.

**Sonraki aşamalar** — Kullanıcıya açık hesap silme işlemi ayrı onay bekler. M4.4 kapanışında yalnız test hesabının veritabanından kaldırılması, ilişkilerin silinmesi ve oturumun geçersizleşmesi doğrulanır.

**Kabul** — İki test hesabı birbirinin verisini okuyamaz veya değiştiremez. Eksik CSRF belirteci 403 döndürür. Aynı katalog ilanı için yinelenen POST 409 döner ve tek takip kalır. Kapanan ilan takipte kalır. Silinen hesabın oturumu geçersizdir, kişisel satır sayısı sıfırdır. Ortak katalog korunur. Kullanıcı doğrulanmamış bir dış ilan URL'sini elle ekleyip durumunu güncelleyebilir; başka kullanıcı erişemez. API verisi için izinli olmayan içerik saklanmaz.

## M5.0 — Gerçek iş ilanı verisi entegrasyonu

[Hazırlık, izin matrisi ve ilk pilot](LIVE_SOURCE_READINESS.md). [Jobicy pilotu](JOBICY_PILOT.md) tamamlandı. Jooble erişimi onay bekliyor. Jooble TR için en fazla üç sorgu, 30 sonuç, tek UTC günü ve sıfır kalıcı ilan içeriği hedeflenir. Jooble çağrı sayısı sıfırdır. Sağlayıcının alan, gösterim, saklama ve yeniden inceleme şartlarını ayrı kaydet. İzin yoksa demo ile manuel takip çalışmaya devam eder.

**Kabul** — Yenilenmiş anahtarın güvenli sürümü ve iptal teyidi, pilot hakkı, kalıcı üç deneme tavanı, açık kullanıcı onayı, gerçek yanıtta doğrulama, atıf ve kalite raporu gerekir. Kişisel kayıtlarla demo ve canlı ilanları karıştırma. Kamuya gösterim ve arşiv için ayrıca izin gerekir.

## M5.1 — Otomatik izleme ve uygulama içi bildirimler

[Yerel Jobicy işletimi](JOBICY_MONITORING.md) ve kullanıcı tercihleri uygulandı. Sürekli izleme için kapalı varsayılan, güvenli kilit kurtarma, istek bütçesi, kaynak durumu ve hesap bazlı tekilleştirme korunur. Daha uzun süreli erişilebilirlik ve tazelik ölçümü ayrı onay ister.

## M5.2 — Türkiye kapsamı ve yetkili kaynak araştırması

[Türkiye kaynak stratejisi](TURKIYE_SOURCE_STRATEGY.md) izin matrisini, üç görüşme adayını ve kamu modelini içerir. Jobicy iki tura yayılan sınırlı sayfalama kullanır.

Öncelik Türkiye’deki teknoloji şirketleri, bankalar, kamu personel alımları, savunma sanayii, staj ve yeni mezun programlarıdır. Önce doğrudan işveren akışları, resmî API ve lisanslı duyuru kanallarını incele. Erişim, önbellek, kalıcı saklama, gösterim, bildirim, atıf, maliyet ve iptal koşullarını kaynak bazında kanıtla. Yazılı izin gerekenleri ayrı tut. Araştırma canlı erişim onayı değildir.

## M5.3 — Türkiye için kişisel kariyer yönetimi

Mevcut takip panosu, liste ve takvim ortak kayıtları kullanır. Kamu, banka, savunma ve özel sektör alımlarında koşullar, kesin kapanış saati, sınav ve görüşmeler kullanıcı tarafından girilir. Hesaba özel uygulama içi hatırlatmalar, [aktarım şartnamesi](AUTHORIZED_FEED_ONBOARDING.md) ve [izin talebi taslakları](PERMISSION_REQUESTS.md) bu aşamadadır.

### İzne bağlı paralel kaynak çalışması

İzinli ikinci kaynağı izole pilot, kapanış doğrulaması ve tekrarlı çalışma ölçümleriyle değerlendir. Türkiye kapsamını kıdem, staj, şehir ve kaynak bazında ölç.

## M5.4 — Kişiselleştirilmiş eşleştirme

[Sana Özel](MATCHING.md) hesap içi, deterministik karşılaştırma ve seçime bağlı ilgili ilan bildirimlerini kapsar. Otomatik ve elle eklenen fırsatlar ile kişisel demo kayıtları ayrıdır. Eksik bilgiler doğrulamaya bırakılır. Yeni canlı sağlayıcı, haricî model ve otomatik başvuru kapsam dışıdır.

## M6 — Üretime dağıtım
M6.1 hazırlığı için [dağıtım kılavuzu](PRODUCTION_RUNBOOK.md), [hazırlık raporu](PRODUCTION_READINESS.md) ve [maliyet karşılaştırması](HOSTING_COMPARISON.md) oluşturuldu. Dağıtım ve beta kullanıcısı açma ayrı onay gerektirir.

Ayrı onay gerekir. M5.0 pilot kararı üretim veya genel kayıt yetkisi vermez.

**Demo kabulü** — Beş kişilik kullanılabilirlik testinde ürün belgesindeki hedef karşılanır. 2 CPU ve 4 GB RAM referans ortamında 10.000 sentetik ilanla 10 eşzamanlı okuyucunun 5 dakikalık arama testinde p95 hedefi 500 ms altıdır. Sonuçları ve test verisini kaydet. Bunlar henüz ölçülmemiş hedeflerdir.

**Canlı kabulü** — En az bir canlı API için doğrulanmış yetkilendirme/izin kapsamı, gerçek yanıtla örnek sözleşme testi, atıf, kota ve saklama kontrolü, gizlilik incelemesi, TLS, yedekten geri yükleme, önceki imaja dönüş ve kaynak kesintisi alarmı doğrulanır. İzin geri çekilince ilgili içerik görünmez. İki bağımsız izinli kaynak doğrulanana kadar çok kaynaklı sürüm yalnızca demo olarak sunulur.

## Karar bekleyen konular ve riskler

| Konu | Karar zamanı | Güvenli varsayım |
|---|---|---|
| Türkiye’ye uygun ilan hacmi ve kullanım hakları | M5.0 pilot, M6 doğrulama | Jobicy pilotu sınırlı, işveren izinli Türkiye kanalları sonraki aday. İzin yoksa rehber, manuel takip ve etiketli demo sürdürülür |
| Aynı pozisyonun farklı URL’lerle yayımlanması | M2 | Yanlış birleştirmeyi azaltmak için ayrı göster |
| Üretim OIDC sağlayıcısı ve barındırma maliyeti | Canlı öncesi | Tek sağlayıcı, tek sunucu. Kesintisiz hizmet garantisi yok |
| Saklama, yedekler, yurt dışı aktarım ve silme | Gerçek kullanıcı verisi alınmadan | Sentetik hesaplarla test et |
| Bildirim eşiği ve filtre öncelikleri | Pilot sonrası | Kullanıcı geri bildirimiyle yeniden değerlendir |
