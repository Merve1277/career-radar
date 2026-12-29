# CareerRadar

> **M5.1** — [M5.1 Jobicy izleme ve uygulama içi bildirimler](docs/JOBICY_MONITORING.md). Yerel otomasyon ve kişisel bildirimler ayrı ayrı açılır. Varsayılanları kapalıdır. Backend için ayrı careerradar_test veritabanında ./mvnw -B clean verify, frontend için npm run typecheck, npm test ve npm run build kullanılır. Testlerde gerçek Jobicy isteği yoktur.

> **M5.0.2** — [M5.0.2 yerel gerçek ilan kataloğu](docs/LOCAL_LIVE_CATALOG.md) yalnız açıkça seçilen geliştirme profilinde çalışır. Varsayılan görünüm demo olarak kalır.

Türkiye’de teknoloji kariyerine başlayanların staj ve iş ilanlarını tek yerde karşılaştırıp başvurularını izleyebileceği bir uygulama.

**Durum** — M3 demo kapsamı tamamlandı. M4.1 yerel OIDC oturumu ve hesap temeli tamamlandı. M4.2 kariyer profili tamamlandı. M4.3 kaydedilen ilanlar tamamlandı. M4 birleştirildi. M5.0 [yalıtılmış Jobicy pilotu](docs/JOBICY_PILOT.md) tamamlandı. Açılış sayfasından panoya, ilan aramasına, ilan detayına ve kurum rehberine ulaşabilirsiniz. Jooble ve diğer canlı entegrasyonlar kapalıdır. Demo ilanlarına başvuru yapılamaz.

## Belgeler

- [Jooble dışındaki kaynaklar ve kullanım koşulları](docs/ALTERNATIVE_JOB_SOURCES.md)

- [M5.0 gerçek kaynak hazırlığı, izin matrisi ve Jooble pilotu](docs/LIVE_SOURCE_READINESS.md)

- [Yerel kimlik sağlayıcısı ve oturum güvenliği](docs/AUTHENTICATION.md)

- [M3 kalite raporu ve ekran görüntüleri](docs/M3_QA.md)
- [Resmi bağlantı kontrolleri](docs/SOURCE_VERIFICATION.md)

- [Veri toplama işletimi](docs/INGESTION_OPERATIONS.md) — Zamanlayıcı, lease, retry, kota ve kurtarma
- [Tasarım sistemi](docs/DESIGN_SYSTEM.md) — Editoryal marka ve açık renkli ürün ekranları
- [Ürün kapsamı](docs/PRODUCT_SPEC.md) — Kullanıcı ihtiyaçları, akışlar ve başarı ölçütleri
- [Mimari](docs/ARCHITECTURE.md) — Modüller, veri toplama, eşleştirme ve işletim
- [Veri modeli](docs/DATA_MODEL.md) — Tablolar, ilişkiler ve bütünlük kuralları
- [API tasarımı](docs/API_DESIGN.md) — İstekler, yanıtlar ve hata davranışları
- [Kaynak araştırması](docs/JOB_SOURCES.md) — Resmi kanallar ve izin durumu
- [Kaynak entegrasyon planı](docs/SOURCE_INTEGRATION_PLAN.md) — Adaylar, izin ve demo planı
- [Yol haritası](docs/ROADMAP.md) — Teslim sırası ve kabul testleri
- [Çalışma kuralları](AGENTS.md) — Dil, güvenlik ve değişiklik yönetimi

## Teknik yaklaşım

React, TypeScript ve Tailwind CSS ile geliştirilecek arayüz aynı alan adındaki Java ve Spring Boot API’sini kullanacak. PostgreSQL hem uygulama verisini hem de zamanlanmış işlerin durumunu saklayacak. Docker Compose ile tek sunucuda başlanacak.

İlan gösterimi yalnız sentetik veriler kullanır. Canlı kaynakların kullanım ve yeniden yayımlama izinleri ayrı ayrı doğrulanacak.

## Yerel çalıştırma

Docker ve Compose v2 çalışır durumda olmalı. Depo kökünde ilk kurulumda:

```sh
cp .env.example .env
```

.env dosyasında DB_PASSWORD alanına kendinize ait rastgele yerel parola girin. Dosya Git tarafından yok sayılır. Ardından tek komutla PostgreSQL, backend ve derlenmiş frontend başlatılır.

```sh
docker compose up --build
```

[CareerRadar](http://localhost:8080) · [Readiness](http://localhost:8080/actuator/health/readiness) · [Liveness](http://localhost:8080/actuator/health/liveness)

Readiness veritabanı kullanılabilirken HTTP 200, bağlantı yokken HTTP 503 üretir. Flyway başlangıçta bekleyen V1–V8 geçişlerini sırayla uygular. Docker Compose veritabanını named volume ile korur. Durdurmak için docker compose down kullanılır; volume korunur.

## Kaynak kodla geliştirme

Java 17 ve Node.js 24 LTS kullanın. Bu Mac üzerinde kurulu Node 24 için export PATH="/opt/homebrew/opt/node@24/bin:$PATH" komutunu kullanın. Maven Wrapper Maven sürümünü otomatik sağlar. Önce depo kökünde docker compose up -d db çalıştırın. Backend için DB_USERNAME, DB_PASSWORD ve özel port/isim seçilmişse DB_URL ortam değişkenlerini yerel shell ortamında ayarlayın. .env dosyasını uygulama güvenilir bir şekilde okuyacak şekilde shell'e yüklemek için kök dizinde `set -a`, `source .env` ve `set +a` komutlarını kullanabilirsiniz (yalnız kendi hazırladığınız güvenilir dosya). Örnek .env, mevcut yerel PostgreSQL kurulumlarıyla çakışmayı azaltmak için 55432 portunu kullanır. Ortamı yükledikten sonra DB_URL değişkenini aşağıdaki gibi ayarlayın. Backend varsayılanı 5432 olsa da Compose örneği 55432 kullanır.

```sh
export DB_URL="jdbc:postgresql://localhost:$DB_PORT/$DB_NAME"
cd backend
./mvnw spring-boot:run
```

Ayrı terminalde:

```sh
cd frontend
npm ci
npm run dev
```

[Frontend geliştirme sunucusu](http://localhost:5173) readiness isteğini localhost:8080'e vekiller. Özel backend portu kullanıyorsanız BACKEND_URL ortam değişkenini ayarlayın. Tam Compose çalıştırmasında frontend ve backend aynı kökenden sunulur.

## M2.1 sentetik veri toplama

Normal açılışta Flyway V2 ve V3 migration'ları kaynak kayıt defterini ve katalog tablolarını hazırlar. Dış kaynakların tamamı kapalıdır; otomatik veri toplama çalışmaz. Yalnız yerel demo verisini açıkça yüklemek için depo kökünde:

```sh
CAREERRADAR_INGESTION_DEMO_RUN=true docker compose up -d --build --wait
```

İki sentetik kaynak (DEMO_JSON ve DEMO_FEED) toplam 20 kaynak kaydı ve 17 benzersiz ilan üretir. İlanlar kurgusaldır, başlık/şirket ve is_demo alanı ile etiketlenmiştir, gerçek başvuru bağlantısı içermez. Tekrar başlatma aynı kayıt kimliklerini korur. Normal başlatmaya dönmek için docker compose up -d komutu kullanılır. Otomatik zamanlayıcı varsayılan olarak kapalıdır. İlan API/UI bu aşamada yoktur.

## M2.2 Jooble Türkiye adaptörü (kapalı)

20 Aralık 2026 tarihinde [Jooble Türkiye API portalı](https://tr.jooble.org/api/about), [REST sözleşmesi](https://help.jooble.org/en/support/solutions/articles/60001448238-rest-api-documentation) ve [bağlantı rehberi](https://help.jooble.org/en/support/solutions/articles/60000922689-how-to-connect-to-the-jooble-rest-api-after-receiving-the-key) yeniden incelendi. Jooble'ın arama sonuçları tam katalog kapsamı sayılmaz. Adaptör ayrı bir JobSearchAdapter olarak geliştirilmiştir, mevcut sentetik ingestion servisine bağlanmaz ve PostgreSQL ilan tablolarına canlı sonuç yazmaz.

- CAREERRADAR_JOOBLE_ENABLED varsayılan false. Kapalı durumda JoobleSearchAdapter bean'i oluşmaz ve anahtar aranmaz.
- Kaynak kayıt defterinde JOOBLE_TR halen kapalı ve PERMISSION_REQUIRED. Gelecekteki aktivasyon için VERIFIED, enabled, belgelenmiş permission_ref ve geçerli review_at gerekir.
- Yetkilendirme sonrasında yalnız yeni, izinli Türkiye API anahtarı backend process environment değişkeni JOOBLE_API_KEY üzerinden sağlanabilir. Mevcut Compose dosyası anahtarı container'a aktarmaz. İzin sonrası dağıtım ortamı bu değişkeni güvenli çalışma anı yapılandırması ile sağlayacaktır. Örnek dosyada değer boştur.
- M2.2'de canlı çağrı yapan HTTP ucu, zamanlanmış görev veya başlangıç tetikleyicisi yoktur. Testlerde yalnızca yerel loopback HTTP sunucusu ve her test için üretilen sentetik anahtar kullanılır.
- İstemci 5 saniye bağlantı ve 20 saniye yanıt süresi, 1 MiB yanıt boyutu sınırı, günlük 80 istek uygulama bütçesi ve yönlendirme yasağı uygular. 401/403 kalıcı erişim engeli, 429 en az bir sonraki UTC gece yarısına kadar bekleme oluşturur. Daha uzun geçerli Retry-After süresi korunur. Otomatik retry yoktur.
- Anahtar yalnız son HTTP transport katmanındaki URL path'ine eklenir. Spring istemcisi sabit redacted yolunu görür, observation kapalıdır. Hatalar sabit hata kodundan oluşur. JDK HTTP/TLS debug logging etkinse istek reddedilir. Yerel ve üretim ortamında HTTP wire logging, tracing ve dış ajanların HTTP URL kaydı kapalı kalmalıdır.
- Jooble'da gösterim, kaynak atfı, saklama/önbellek süreleri, kişisel takip referansı ve sağlayıcı koşulları kesinleşmeden canlı istek yapılmayacak. [Entegrasyon planı](docs/SOURCE_INTEGRATION_PLAN.md) aktivasyon gereksinimlerini içerir.

## M2.3 zamanlanmış sentetik veri toplama

Varsayılan kapalı zamanlayıcıyı yalnız izinli yerel fixture kaynakları için etkinleştirmek üzere:

```sh
CAREERRADAR_INGESTION_SCHEDULER_ENABLED=true docker compose up -d --build --wait
```

Varsayılan poll ve ilk gecikme 60 saniye, kaynak aralığı 360 dakika, lease süresi 60 saniyedir. V5, atomik request/attempt bütçesini, çalışma süresini, deneme sayaçlarını ve lease kontrolünü saklar. Tüm otomatik retry denemeleri bütçeye dahil olur. Jooble arama adaptörü zamanlayıcıya bağlı değildir; gerçek kaynaklar kapalı kalır. Ayarlar, güvenli kurtarma ve gözlem sorguları [işletim kılavuzunda](docs/INGESTION_OPERATIONS.md) yer alır.

## M3.1 genel bakış panosu

Açılış sayfasındaki “Panoya git” bağlantısını veya [panoyu](http://localhost:8080/dashboard) açın. Vite geliştirme sunucusunda yol [localhost:5173/dashboard](http://localhost:5173/dashboard) olur. Vite /api ve readiness isteklerini aynı backend’e iletir.

Pano salt okunurdur. Boş katalogda örnek kayıtları görmek için yukarıdaki M2.1 tek seferlik yükleme komutunu kullanın. Yenile düğmesi yalnız mevcut kataloğu okur. Kaynaklarda “İzinli” ifadesi katalogda gösterim iznini belirtir. Zamanlayıcı ve canlı Jooble erişimi kapalı kalır. Tarihler Türkiye saatidir.

## M3.2 ilan keşfi

Panodaki **İlanları keşfet** bağlantısı [ilan aramasını](http://localhost:8080/jobs) açar. Vite kullanıyorsanız [geliştirme sunucusundaki ilanları](http://localhost:5173/jobs) açın. İlk kurulumda katalog boşsa M2.1 yükleme komutunu kullanın. V6 mevcut demo verisini otomatik düzeltir. Eski sürümle veri aktarımını durdurduktan sonra güncel backend’i başlatın.

Başlık, şirket veya teknoloji yazıp Ara düğmesine basın. Şehir, deneyim, istihdam türü ve çalışma biçimi seçimleri hemen uygulanır. Sıralama ve filtre değişiklikleri ilk sayfaya döner. Her sayfada varsayılan olarak altı ilan gösterilir. Sonuç URL’sini paylaşabilirsiniz. Arama metni tarayıcı geçmişinde görüneceğinden kişisel bilgi girmeyin.

Doğrulama için [İzmir’deki hibrit stajları](http://localhost:8080/jobs?cityCode=35&level=INTERN&employmentType=INTERNSHIP&workMode=HYBRID) açın. Standart demo verisinde iki sonuç beklenir. Filtreleri kaldırınca 17 benzersiz ilan, panoda 7 staj ilanı görünür. Canlı kaynak erişimi ve başvuru işlevleri kapalıdır.

## M3.3 ilan detayı ve kaynak rehberi

[İlanlar](http://localhost:8080/jobs) veya [pano](http://localhost:8080/dashboard) üzerinden bir ilanı seçin. Kartlara Tab ile ulaşabilir, Enter ile açabilirsiniz. İlanlara dön bağlantısı önceki filtreleri, sıralamayı ve sayfayı korur. Panodan gelindiğinde son ilanlar bölümüne dönülür. V7 açıklama ve gereksinim sütunlarını boş olarak ekler. Demo ilanlarına başvuru yapılamaz.

[Kaynak rehberi](http://localhost:8080/sources) demo yüklemesi olmadan da çalışır. Kurum adı ve kategori birlikte filtrelenir. Bağlantılar yalnızca kullanıcı açtığında yeni sekmeye gider. Kurumlar otomatik izlenmez. Rehberdeki sayı kurum sayısıdır. Vite üzerinde aynı yollar 5173 portundadır.

## M4.1 yerel oturum açma

Normal Compose kurulumunda sağlayıcı tanımlı değildir. İlanları ve rehberi giriş yapmadan kullanabilirsiniz. OIDC denemesi için Docker, uygulama için Java 17, Keycloak için ayrıca JDK 21 ve frontend için Node 24 gerekir. Mac dışında betik için JAVA_HOME değerini JDK 21’e ayarlayın. Ücretli hizmet veya bulut hesabı gerekmez.

1. Depo kökünde `docker compose up -d db` ile PostgreSQL’i açın. Ayrı bir terminalde `./dev/oidc/start.sh` çalıştırın. Yalnız bu denemede kullanacağınız en az 12 karakterlik geçici bir parola seçin. Gerçek hesap bilgisi kullanmayın. Betik giriş sırasında parolayı göstermez. Keycloak 127.0.0.1:18181 üzerinde başlayana kadar bekleyin.
2. İkinci terminalde yerel DB değişkenlerini yukarıdaki gibi yükleyin. Java 17 ile depo kökünden aşağıdaki komutları çalıştırın. 8080 doluysa farklı bir SERVER_PORT kullanıp Vite için BACKEND_URL tanımlayın.

```sh
export DB_URL="jdbc:postgresql://localhost:$DB_PORT/$DB_NAME"
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=local-oidc -Dspring-boot.run.arguments=--spring.config.additional-location=file:../dev/oidc/
```

3. Üçüncü terminalde frontend dizininden `npm ci` ve `npm run dev` çalıştırın. [Giriş sayfasını](http://127.0.0.1:5173/login) açın. Tarayıcıda 127.0.0.1 kullanın. localhost farklı bir çerez kökenidir. Keycloak’a yönlendirildiğinizde kullanıcı adı olarak `demo`, parola olarak birinci adımda seçtiğiniz değeri kullanın. [Hesabım](http://127.0.0.1:5173/account) ekranından çıkış yapabilirsiniz.

Betik Docker imajından sabitlenmiş dağıtımı geçici dizine çıkarır ve Keycloak’ı yerel JVM’de çalıştırır. Ctrl+C ile durdurun. Yeni başlatmada parola yeniden seçilir. İçe aktarılan yerel kimlik sabittir. Bu kurulum yalnız izole geliştirme veritabanıyla kullanılmalıdır. [Mimari ve testler](docs/AUTHENTICATION.md).

## Test ve derleme

PostgreSQL çalışırken aynı backend DB ortam değişkenleriyle backend dizininde ./mvnw -B verify çalıştırın. Test için ayrı bir yerel PostgreSQL veritabanı kullanın. Örneğin depo kökünde `docker compose exec -T db sh -c 'createdb -U "$POSTGRES_USER" careerradar_test'` komutunu bir kez çalıştırın, ardından DB_URL değerini `jdbc:postgresql://localhost:$DB_PORT/careerradar_test` olarak ayarlayın. M2.1, Jooble kota, M2.3, M3.1, M3.2, M3.3, M4.1, M4.2, M4.3 ve M4.4 entegrasyon testleri m2_integration, jooble_integration, scheduling_integration, scheduled_workflow, dashboard_integration, search_integration ve identity_integration adlı ayrı Flyway şemalarında çalışır. Yalnız test kayıtlarını temizlerler. Ürün veya canlı veritabanı üzerinde test çalıştırmayın. Frontend dizininde npm ci, npm run typecheck, npm test ve npm run build komutlarını çalıştırın. GitHub Actions ayrı backend ve frontend işleri çalıştırır; backend testinde geçici PostgreSQL servisi kullanır.

## Sürüm tercihleri

- Java 17 LTS (kurulu 17.0.18) ve Spring Boot 4.2.1. [Spring Boot gereksinimleri](https://docs.spring.io/spring-boot/system-requirements.html) Java 17 uyumluluğunu belgeler.
- Maven Wrapper 3.3.4 ve Maven 3.9.12.
- Node.js 24 LTS. Kurulu varsayılan Node 20 yaşam döngüsünü tamamladığından mevcut Homebrew Node 24 kullanılır. [Node sürümleri](https://nodejs.org/en/about/previous-releases).
- React 19.3.1, Vite 8.4.4, TypeScript 7.1.2, Tailwind CSS 4.3.5, Vitest 5.1.2. Tam bağımlılık ağacı package-lock.json ile sabitlenir.
- Bricolage Grotesque Variable ve Fraunces Variable 5.3.2, yerel Fontsource paketleri. Radar illüstrasyonu CSS ile oluşturulur.
- PostgreSQL 17 Alpine; Flyway ve PostgreSQL JDBC sürümleri Spring Boot dependency management tarafından seçilir.

## Regresyon

Ayrı test veritabanını yukarıdaki gibi hazırladıktan sonra depo kökünden çalıştırın. DB_URL, DB_USERNAME ve DB_PASSWORD yalnız yerel test ortamından alınır.

```sh
(cd backend && ./mvnw -B clean verify)
(cd frontend && npm ci && npm run typecheck && npm test && npm run build && npm audit)
git diff --check
gitleaks git --redact --log-opts="origin/main..HEAD" .
```

Gitleaks ayrı bir yerel araçtır. Tarayıcı akışları, kesinti senaryoları, veri hacmi ve sınırlamalar [M3 kalite raporunda](docs/M3_QA.md) yer alır. Kesinti ve yük testleri için yalnızca atılabilir bir ortam kullanın.

## Gizli bilgiler

Gerçek anahtarlar ve parolalar sadece backend çalışma ortamına aktarılır. .env.example boş parola alanı içerir. VITE_ isimli değişkenlere sır konmaz; bunlar tarayıcıya açılabilir. Gerçek .env, yerel yapılandırmalar ve anahtar dosyaları Git ve Docker build context dışındadır. CI yalnız geçici test veritabanı için kurgusal kimlik bilgisi kullanır. Actuator sadece health uçlarını yayımlar ve bileşen ayrıntısını gizler. Üretim için ayrı roller, TLS ve sır yönetimi canlıya geçiş aşamasında uygulanacaktır.

## M4.2 kariyer profili

Yerel oturum açma adımlarını tamamlayın. Girişten sonra Hesabım → Kariyer profilim bağlantısını açın. /profile sayfasında tüm alanlar isteğe bağlıdır. Beceriler, roller ve sektörler Enter veya Ekle ile eklenir. Kaydet, henüz eklenmemiş metinleri de işler. Vazgeç son kayıtlı değerlere döner. Çıkış yapıp aynı sentetik hesapla yeniden giriş yaptığınızda profil PostgreSQL’den yüklenir.

Yerel deneme için yalnız sentetik bilgi kullanın. Oturum sona erince kaydedilmemiş taslak silinir. Tarayıcının sayfadan ayrılma uyarısı mobil uygulamanın zorla kapatılması gibi durumlarda garanti edilmez. [API sözleşmesi](docs/API_DESIGN.md) ve [oturum sınırları](docs/AUTHENTICATION.md).

### macOS üzerinde çevrimdışı frontend kontrolü

iCloud'un yalnız bulutta tuttuğu bağımlılıklar derlemeyi durdurabilir. `ls -lO` çıktısındaki `dataless` işareti yerel içerik bulunmadığını gösterir. Finder'da yerel tutma seçeneği kullanılabilir. Alternatif olarak npm önbelleği tam ise depo kökünden aşağıdaki komutları çalıştırın. Projeye ve mevcut node_modules dizinine dokunmadan kilitli sürümlerle geçici bir kopyayı doğrular.

```sh
check_dir="$(mktemp -d /private/tmp/career-check.XXXXXX)" &&
cp -R frontend/src frontend/index.html frontend/package*.json frontend/tsconfig.json frontend/vite.config.ts "$check_dir/" &&
(cd "$check_dir" && npm ci --offline --no-audit --no-fund && npm run typecheck && npm test && npm run build)
```

## M4.3 kaydedilen ilanlar

Yerel OIDC kurulumu ile giriş yapın. Panoda, arama sonuçlarında veya ilanın detayında yer imi simgesini seçin. Kaydedilen ilanlar menüsü /saved-jobs sayfasını açar. Dolu simge kaydı kaldırır. Kayıt başvuru göndermez. Kişisel liste yalnız erişilebilir ve açık demo ilanlarını gösterir. Katalog ve kaynak rehberi oturum olmadan da kullanılabilir.

Liste sayfa başına sekiz kayıt gösterir ve ilk veya son kaydedilene göre sıralanır. İlan detayından geri dönüldüğünde sayfa ve sıralama korunur. Testlerde iki sentetik hesabın yalıtımı, CSRF, yinelenen ve eşzamanlı kayıt, görünürlük ve oturum yenileme denetlenir. Gerçek yerel oturumla boş liste, sayfa geçişi, klavye, hata sonrası tekrar deneme ve çıkıştan sonra kalıcılık ayrıca sınandı.

[Masaüstü](docs/screenshots/m4/saved/saved-1440.png) · [Tablet](docs/screenshots/m4/saved/saved-768.png) · [Mobil](docs/screenshots/m4/saved/saved-390.png)

## M4.4 kişisel başvuru takibi

Yerel OIDC oturumuyla /applications sayfasında Başvurularım → Yeni kayıt yolunu izleyin. Şirket veya kurum ve pozisyon gereklidir. Şehir, HTTPS bağlantısı, son başvuru günü, başvuru tarihi, görüşme tarihi ve notlar isteğe bağlıdır. Testlerde yalnız kurgusal veriler kullanın ve Demo kaydı seçeneğini işaretleyin. Kaydedilen ilanlar → Takibe al seçeneği formu hazırlar. Kaydet seçilene kadar kayıt oluşmaz. Kaydedilen ilanı kaldırmak takibi silmez.

Durum seçimi kişisel kayıt tutar. Başvuru göndermez, başvuru tarihini doldurmaz ve bağlantıya erişmez. Kart başlığı veya düzenleme düğmesi ayrıntıları ve durum geçmişini açar. Silme onay gerektirir. Pano ve liste aynı kayıtları gösterir. Üst istatistikler yalnız kişisel kayıtlardan, pano başlıkları filtrelenen tüm kayıtlardan hesaplanır.

[Kimliği doğrulanmış masaüstü](docs/screenshots/m4/applications/apps-1440.png) · [Tablet](docs/screenshots/m4/applications/apps-768.png) · [Mobil liste](docs/screenshots/m4/applications/applist-390.png) · [Düzenleme](docs/screenshots/m4/applications/appedit-1440.png)

Mevcut backend ve frontend test komutları M4.4 kapsamını da çalıştırır. Çalışan yerel JAR dosyasını yerinde değiştirmeyin. Derleme ve önizleme süreçlerinde farklı dosyalar kullanın.

Jobicy için ağsız adaptör ve yerel kayıt testleri backend dizininde `./mvnw -B -Dtest=JobicyAdapterTest test` ile çalışır. Gerçek bir API çağrısı yapmaz.

## M5.2 — Türkiye kaynakları

[Türkiye kaynak stratejisi](docs/TURKIYE_SOURCE_STRATEGY.md) ve [Jobicy sayfalama sınırları](docs/JOBICY_MONITORING.md). Yeni sağlayıcı etkinleştirilmedi. V14 mevcut yerel izleyicinin devam durumunu saklar.

## M5.3 — Türkiye için kişisel başvuru takvimi

Yerel OIDC hesabıyla /applications → Yeni kayıt yolunu izleyin. Kurum ve pozisyonu girin. Bilinmeyen koşulları boş bırakın. KPSS, eğitim ve belgeler bölümüne yalnız ilanda belirtilen koşulları yazın. Belge yüklenmez. Duyuru ve başvuru bağlantıları doğrulanmış sayılmaz ve sunucu tarafından açılmaz.

Takvim görünümünde ay değiştirin, işaretli bir güne veya gündemdeki kayda basın. Başvuru açılışı, son gün, başvuru, sınav ve görüşme tarihleri mevcut pano ve listeyle aynı kayıtlardan gelir. Saatler Europe/Istanbul kullanır. Saat girilmemişse yalnızca gün gösterilir.

Her kayıtta 7, 3 ve 1 gün öncesi ayrı seçilebilir. Bu tercihler son başvuru, sınav ve görüşmeye birlikte uygulanır. Varsayılan kapalıdır. Bildirimler sekmesinde görünür, e-posta gönderilmez. Açık oturumda sayaç yaklaşık dakikada bir yenilenir. Yerel Jobicy izleyicisinin açık olması gerekmez.

Yukarıdaki tam regresyon ve üretim derleme komutları bu kapsamı da içerir. İzole test veritabanında backend için ./mvnw -B clean verify, frontend için npm run typecheck, npm test ve npm run build çalıştırın.

[Veri aktarım şartnamesi](docs/AUTHORIZED_FEED_ONBOARDING.md) · [Gönderilmemiş izin taslakları](docs/PERMISSION_REQUESTS.md)

[Takvim](docs/screenshots/m53/calendar-1440.png) · [Tablet](docs/screenshots/m53/calendar-768.png) · [Mobil](docs/screenshots/m53/calendar-390.png) · [Hatırlatmalar](docs/screenshots/m53/reminders.png) · [Bildirim kutusu](docs/screenshots/m53/inbox.png)

## M5.4 — Sana Özel

Oturum açın, /profile üzerinde tercih ve becerilerinizi kaydedin. /matches üzerinde aktif Jobicy ilanları, planlanan manuel fırsatlar ve kişisel demo örnekleri ayrı gruplardadır. İlan başlığı ayrıntıyı açar. Karşılaştırmayı incele bağlantısından tercih farklarına ve kontrol edilecek koşullara bakın. Kayıt oluşturmak veya karşılaştırmak başvuru göndermez.

Bildirimler sayfasında yerel katalog mevcutsa yeni ilanları açtıktan sonra Yalnızca ilgili fırsatlar seçilebilir. Filtre takvim hatırlatmalarını değiştirmez. Canlı eşitleme varsayılan olarak kapalı kalır.

[Karşılaştırma kuralları ve örnekler](docs/MATCHING.md) · [Masaüstü](docs/screenshots/m54/matches-1440.png) · [Tablet](docs/screenshots/m54/matches-768.png) · [Mobil](docs/screenshots/m54/matches-390.png)

## M6.1 private beta preparation

[Deployment runbook](docs/PRODUCTION_RUNBOOK.md), [readiness report](docs/PRODUCTION_READINESS.md) and [zero-cost hosting comparison](docs/HOSTING_COMPARISON.md) describe the proposed private beta. The budget is strictly $0; no paid trial, billable resource or domain is authorized. `docker compose --env-file deploy/private.env.example -f deploy/compose.beta.yaml config -q` checks syntax with placeholder values and defaults the proxy to loopback. It does not start the stack. Real values belong in an untracked `deploy/private.env` with mode 0600. Backend verification uses `./mvnw -B clean verify` with a separate PostgreSQL test database; frontend verification uses `npm run typecheck`, `npm test` and `npm run build`. Do not deploy until the readiness gates have been exercised and approved.
