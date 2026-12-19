# CareerRadar

Türkiye’de teknoloji kariyerine başlayanların staj ve iş ilanlarını tek yerde karşılaştırıp başvurularını izleyebileceği bir uygulama.

**Durum** — M1 geliştirme ortamı ve M2.1 sentetik katalog/veri toplama temeli. İlan arayüzleri ve canlı kaynaklar sonraki aşamalardadır.

## Belgeler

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

İlk ilan gösterimi sentetik verilerle yapılacak. Canlı kaynakların kullanım ve yeniden yayımlama izinleri ayrı ayrı doğrulanacak.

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

Readiness veritabanı kullanılabilirken HTTP 200, bağlantı yokken HTTP 503 üretir. Flyway başlangıçta V1 migration çalıştırır. Docker Compose veritabanını named volume ile korur. Durdurmak için docker compose down kullanılır; volume korunur.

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

İki sentetik kaynak (DEMO_JSON ve DEMO_FEED) toplam 20 kaynak kaydı ve 17 benzersiz ilan üretir. İlanlar kurgusaldır, başlık/şirket ve is_demo alanı ile etiketlenmiştir, gerçek başvuru bağlantısı içermez. Tekrar başlatma aynı kayıt kimliklerini korur. Normal başlatmaya dönmek için docker compose up -d komutu kullanılır. Zamanlayıcı, canlı HTTP adaptörü ve ilan API/UI bu aşamada yoktur.

## Test ve derleme

PostgreSQL çalışırken aynı backend DB ortam değişkenleriyle backend dizininde ./mvnw -B verify çalıştırın. Test için ayrı bir yerel PostgreSQL veritabanı kullanın. Örneğin depo kökünde `docker compose exec -T db sh -c 'createdb -U "$POSTGRES_USER" careerradar_test'` komutunu bir kez çalıştırın, ardından DB_URL değerini `jdbc:postgresql://localhost:$DB_PORT/careerradar_test` olarak ayarlayın. M2.1 entegrasyon testleri ayrıca m2_integration adlı ayrı Flyway şemasında çalışır ve burada yalnız sentetik kayıtları temizler. Ürün veya canlı veritabanı üzerinde test çalıştırmayın. Frontend dizininde npm ci, npm run typecheck, npm test ve npm run build komutlarını çalıştırın. GitHub Actions ayrı backend ve frontend işleri çalıştırır; backend testinde geçici PostgreSQL servisi kullanır.

## Sürüm tercihleri

- Java 17 LTS (kurulu 17.0.18) ve Spring Boot 4.2.1. [Spring Boot gereksinimleri](https://docs.spring.io/spring-boot/system-requirements.html) Java 17 uyumluluğunu belgeler.
- Maven Wrapper 3.3.4 ve Maven 3.9.12.
- Node.js 24 LTS. Kurulu varsayılan Node 20 yaşam döngüsünü tamamladığından mevcut Homebrew Node 24 kullanılır. [Node sürümleri](https://nodejs.org/en/about/previous-releases).
- React 19.3.1, Vite 8.4.4, TypeScript 7.1.2, Tailwind CSS 4.3.5, Vitest 5.1.2. Tam bağımlılık ağacı package-lock.json ile sabitlenir.
- Bricolage Grotesque Variable ve Fraunces Variable 5.3.2, yerel Fontsource paketleri. Radar illüstrasyonu CSS ile oluşturulur.
- PostgreSQL 17 Alpine; Flyway ve PostgreSQL JDBC sürümleri Spring Boot dependency management tarafından seçilir.

## Gizli bilgiler

Gerçek anahtarlar ve parolalar sadece backend çalışma ortamına aktarılır. .env.example boş parola alanı içerir. VITE_ isimli değişkenlere sır konmaz; bunlar tarayıcıya açılabilir. Gerçek .env, yerel yapılandırmalar ve anahtar dosyaları Git ve Docker build context dışındadır. CI yalnız geçici test veritabanı için kurgusal kimlik bilgisi kullanır. Actuator sadece health uçlarını yayımlar ve bileşen ayrıntısını gizler. Üretim için ayrı roller, TLS ve sır yönetimi canlıya geçiş aşamasında uygulanacaktır.
