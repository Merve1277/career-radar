# M4.1 kimlik ve oturum kararı

20 Aralık 2026 · [Yerel kurulum](../README.md#m41-yerel-oturum-açma) · [API](API_DESIGN.md) · [Veri modeli](DATA_MODEL.md)

## Sağlayıcı

Yerel geliştirmede Keycloak 26.8.3 seçildi. Tek bir sağlayıcıyla standart OIDC akışını gerçek tarayıcıda test etmek için bulut hesabı, ücretli hizmet, özel parola deposu veya gerçek kullanıcı bilgisi gerekmez. Uygulama Java 17 ve Spring Boot 4.2.1 üzerinde kalır. Keycloak ayrı bir Java 21 sürecidir. Üretim sağlayıcısı onaylanmadı.

dev/oidc/start.sh resmi imajı özet değeriyle sabitler, dağıtımı geçici bir dizine çıkarır ve realm tanımını içe aktarır. Geçici çalışma dizini normal kapanışta silinir. Yerel kullanıcı adı demo, parola etkileşimli olarak seçilir. Yalnız test için sabit sentetik kullanıcı kimliği kullanılır. Genel kayıt, parola sıfırlama, doğrudan parola akışı, örtük akış ve servis hesapları kapalıdır. Yerel profil zorunlu kişisel bilgi istemez. Geliştirme dosyaları JAR ve uygulama imajına dahil edilmez.

## Oturum sınırı

1. GET /api/v1/auth/login tarayıcıyı aynı kökendeki sabit yetkilendirme yoluna taşır. Sağlayıcı tanımlı değilse 503 döner. Keycloak önceden hazır olmalıdır. Etkin yerel profil başlarken Spring sağlayıcı keşfi yapar.
2. Spring Security Authorization Code ve PKCE S256 kullanır. Yalnız openid kapsamı istenir. İzin verilen dönüş adresleri tam olarak tanımlıdır. state, nonce, imza, sağlayıcı, hedef kitle ve süre kontrolleri kütüphaneye aittir. Başarı hedefi /account, başarısızlık hedefi /login?error=authentication olur. İstemciden yönlendirme hedefi alınmaz.
3. Başarılı girişte oturum kimliği değiştirilir. Doğrulanmış ID belirtecindeki iss ve sub ile kalıcı hesap bulunur veya oluşturulur. Sağlayıcı erişim ve yenileme belirteçleri sonradan kullanılmaz. Güvenlik bağlamına uygulama UUID’si ve kullanıcı rolü kaydedilir. Tarayıcı depolarına kimlik belirteci yazılmaz.
4. CRSESSION çerezi HttpOnly, SameSite=Lax, Path=/ ve varsayılan Secure ayarındadır. Yalnız açıkça seçilen yerel HTTP profilinde Secure kapalıdır. URL ile oturum takibi kapalıdır. Sunucuda 30 dakika hareketsizlik veya süreç yeniden başlatma oturumu bitirir. Hesap kaydı korunur.
5. Spring CSRF koruması açık kalır. GET /api/v1/session ile alınan maskeli değer yalnız arayüz belleğinde tutulur. Çıkış POST ve X-CSRF-TOKEN gerektirir. SecurityContextLogoutHandler uygulama oturumunu geçersiz kılar, çerez kaldırılır. Keycloak oturumu bağımsızdır. Sonraki girişte prompt=login yeniden kimlik doğrulaması ister.
6. Kimlik yanıtları no-store kullanır. Katalog, rehber ve readiness/liveness açık kalır. Kişisel hesap yalnız GET /api/v1/me üzerinden kendi oturumuna sunulur. Diğer yollar varsayılan olarak kapalıdır. Hesap ekranı görünür olduğunda oturum tekrar okunur.

## Kontroller ve sınırlar

Yerel test sağlayıcısı geçici RSA anahtarıyla imzalı test yanıtları üretir. Geçersiz state ve nonce, iki ayrı oturum, aynı kimlikle yeniden giriş, farklı issuer, CSRF yokluğu ve oturumlar arası CSRF reddi sınanır. Normal test paketi Keycloak gerektirmez. Gerçek yerel Keycloak akışında tarayıcı yönlendirmesi, çerez değişimi, çıkış ve anonim erişim de kontrol edildi.

[Giriş masaüstü](screenshots/m4/login-1440.png) · [Giriş mobil](screenshots/m4/login-390.png) · [Hesap masaüstü](screenshots/m4/account-1440.png) · [Hesap mobil](screenshots/m4/account-390.png)

Tek süreçli bellek oturumları çoklu sunucu dağıtımı için yeterli değildir. Yerel HTTP yalnız güvenilir geliştirme makinesine uygundur. Üretim öncesi sağlayıcı ve kayıt politikası, TLS, güvenilir vekil ayarları, hız sınırlama, merkezi çıkış ihtiyacı, saklama ve silme süreçleri ayrıca onaylanmalıdır. [M3 kalite raporundaki sınırlamalar](M3_QA.md) sürer.

## Resmi kaynaklar

Spring Security 7.2.1 için [OIDC istemci kurulumu](https://docs.spring.io/spring-security/reference/servlet/oauth2/login/core.html), [Authorization Code ve PKCE](https://docs.spring.io/spring-security/reference/servlet/oauth2/client/authorization-grants.html), [oturum yönetimi](https://docs.spring.io/spring-security/reference/servlet/authentication/session-management.html), [CSRF](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html) ve [çıkış](https://docs.spring.io/spring-security/reference/servlet/authentication/logout.html) incelendi. Keycloak için [resmi dağıtım](https://www.keycloak.org/downloads), [imaj](https://www.keycloak.org/server/containers) ve [realm içe aktarma](https://www.keycloak.org/server/importExport) belgeleri kullanıldı.

Yerel Keycloak, dev/oidc/themes/careerradar altındaki login temasını yükler. Türkçe mesajlar ve CSS özelleştirildi. Form, parola işleme ve hata akışı sağlayıcının kendi şablonunda kalır. Tema değişikliklerinden sonra start.sh yeniden başlatılır.

## M4.2 oturum sınırı

/profile yalnız HTML kabuğudur. GET ve PUT /api/v1/me/profile işleminde Spring Security oturumundaki uygulama UUID’si kullanılır. İstemci hesap seçemez. PUT oturuma bağlı CSRF değeri gerektirir. Taslak yalnız React belleğinde tutulur. Sekme yeniden görünür olduğunda hesap denetlenir. Hesap değişimi, geçersiz oturum, kayıtta 401/403 veya süre sınırı formu temizler. Girişten sonra yalnız son başarılı kayıt geri gelir. Oturum süresi dolmadan önce kaydedin.

İki farklı sentetik kimlik için izolasyon ve başka oturumun CSRF değerinin reddi IdentityIntegrationTest içinde yerel OIDC taklidiyle sınanır. Gerçek yerel Keycloak denemesi için yalnız demo hesabını kullanın. Genel kayıt kapalıdır.

### 22 Aralık 2026 yerel doğrulaması

Chrome ile gerçek yerel sağlayıcıda hatalı parola, giriş, kayıt, sayfa yenileme, vazgeçme, ayrılma uyarısı, çıkış ve yeniden giriş denendi. Düzenleme sırasında test tarayıcısının oturum çerezi kaldırılınca PUT 403 döndü ve form temizlendi. Bu test gerçek 30 dakikalık bekleme süresini ölçmez. [Giriş](screenshots/m4/profile/login-1440.png), [sağlayıcı](screenshots/m4/profile/provider-390.png), [hesap](screenshots/m4/profile/account-768.png) ve [profil](screenshots/m4/profile/profile-1440.png) örnekleri yalnız sentetik veridir.

### M4.2 son kontrol

Önceki tekil /me 500 yanıtına ait tam yığın izi korunmadı. Eski sürecin filtrelenmiş çıktısı nedeni belirlemek için yeterli değildi. PostgreSQL bağlantı kabul etti, incelenen 48 saatlik veritabanı günlüklerinde bağlantı sınırı veya bağlantı kesme belirtisi bulunmadı. Onarlı gruplarda 100 kimliği doğrulanmış okuma başarılı oldu. Çalışan JAR’ın yeniden paketlenmesi de gözlem sırasında gerçekleşmişti. Bu olayın nedeni doğrulanamadı.

Ayrı bir regresyon testi, açık oturumun hesap satırı kaybolduğunda /me için 500 yanıtını yeniden üretti. Artık eksik satırda oturum geçersiz kılınır ve 401 döner. Bağlantı arızaları eksik hesap sayılmaz. Bu senaryonun ilk olayla aynı olduğu kanıtlanmadı.

## M4.4 özel takip kayıtları

/applications yalnız herkese açık arayüz kabuğudur. Liste, ayrıntı, geçmiş ve kayıt değişiklikleri oturum sahibine aittir. İstekle gönderilen hesap kimliği kullanılmaz. Form taslakları ve özel notlar yalnız React belleğindedir, tarayıcı depolamasına yazılmaz. Kalıcı kayıtlar PostgreSQL'dedir. Oturum kaybında ekran temizlenir. Kaydedilmemiş değişiklikler kaybolabilir. Sentetik test kullanıcılarının gerçek kişisel bilgi girmemesi gerekir.

### M4 kapanışında kalan riskler

- /me isteğinde eksik hesabın oturumu kapatılır. İzole PostgreSQL testinde hesap satırı kaldırılınca profil, kayıtlar, başvurular ve geçmiş silinir, ortak ilan korunur. Kullanıcıya açık hesap silme, yeniden kimlik doğrulama ve tüm cihazlardan oturum iptali üretim öncesi ayrı teslimdir.
- Uygulama belleğindeki oturumlar yeniden başlatmada sonlanır. Üretim kimlik sağlayıcısı, oturum altyapısı, saklama ve silme kuralları, yedek geri yükleme ve özel notlara erişim denetimi ayrıca doğrulanmalıdır. Gerçek kişisel verilerle kullanım onaylanmadı.
- Başvuru listesi tüm kayıtları ve notları tek istekte getirir. Yük testi, sunucuda sayfalama ve özet yanıtta özel notları hariç tutma üretim öncesinde ele alınmalıdır. Remote WebDriver kapalı Safari ve kurulu olmayan Firefox için tarayıcı uyumluluğu henüz doğrulanmadı.
- M4.4 yerel işletim kontrolünde Maven bağımlılık listesindeki 108 paket OSV ile, frontend kilit dosyası npm audit ile sorgulandı. O anda bilinen açık dönmedi. Bu sonuçlar sürekli güvenlik izlemesinin yerini tutmaz.
