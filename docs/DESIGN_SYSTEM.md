# CareerRadar Design System

19 Aralık 2026 • M1 editoryal kimliği onaylandı. Aşağıdaki dashboard kuralları gelecekteki ürün ekranları için tasarım yönüdür. Kimlik doğrulaması, ilan listesi ve kişisel takip ekranları M1 kapsamında geliştirilmemiştir.

## Marka ve tasarım ilkeleri

CareerRadar, Türkiye'de teknoloji kariyerine başlayan adaylar için keşif ve yön bulma fikrini taşır. Görsel karakter genç, özenli ve editoryaldir. Radar motifi fırsat keşfini temsil eder. Gerçek ilan sayısı veya eşleşme puanı gibi görünmemelidir.

- Açılış sayfasında geniş krem zemin, erik tonlu güçlü tipografi, asimetrik renk blokları ve özgün radar kompozisyonu korunur.
- Oturum açılmış ekranlarda açık renkli, sakin ve okunabilir çalışma alanı önceliklidir. Aynı kelime markası, radar sembolü, tipografi ve renk ailesiyle süreklilik sağlanır.
- Radar halkaları, mercan tarama dilimi ve lime sinyaller marka illüstrasyonlarında kullanılabilir. İlan satırları, form ve filtrelerde yoğun süslemeden kaçınılır.
- Dış tasarım referansları yalnızca hiyerarşi, boşluk, okunabilirlik ve etkileşim kalitesi için ilham olabilir. Başka ürünlerin düzeni, görsel varlığı, logosu, metni veya ayırt edici arayüzü kopyalanmaz.

## Renk paleti

| Token | HEX | Rol |
|---|---|---|
| cream | #F8F5ED | Ana zemin, editoryal alanlar |
| plum | #28233D | Ana metin, logo, koyu birincil düğme |
| lavender | #8064DE | Marka vurgusu, illüstrasyon, odak halkası gerektiğinde |
| coral | #FF795D | Dikkat, hata yüzeyi, radar tarama dilimi |
| lime | #DCEF91 | Başarılı durum, seçili vurgu, radar sinyali |
| surface | #FFFEFA | Önerilen açık dashboard yüzeyi |
| lavender-soft | #EEE9FC | Önerilen seçili navigasyon ve filtre yüzeyi |
| lavender-border | #D8CFEE | Önerilen dekoratif ayırıcılar |
| text-muted | #625D72 | Okunabilir ikincil metin |
| lavender-ink | #5943AA | Açık zeminde bağlantı ve küçük vurgu metni |
| error-ink | #9C392A | Açık zeminde hata metni |
| success-ink | #355C25 | Açık zeminde başarı metni |

İlk beş renk onaylı kimliktir. Ek tokenlar dashboard tasarımı için öneridir ve uygulamadan önce kontrast testi yapılır. Küçük metin için erik veya koyu vurgu tonlarını seç. Pastel lavanta, lime ve mercan yüzeylerde erik metin kullan. Renk tek başına durum anlamı taşımaz. Dekoratif çizgiler ile etkileşimli alan sınırlarını ayır.

## Tipografi

| Kullanım | Font ve önerilen ölçü |
|---|---|
| Marka / editoryal başlık | Bricolage Grotesque Variable, büyük ve sıkı dizgi |
| Editoryal vurgu | Fraunces Variable italic, kısa vurgu sözcüğü |
| Dashboard sayfa başlığı | Bricolage Grotesque, 28–36 px, 650–750 ağırlık |
| Bölüm başlığı | Bricolage Grotesque, 20–24 px |
| İlan başlığı | Bricolage Grotesque, 17–20 px, 650–750 |
| Gövde ve filtreler | Bricolage Grotesque, 15–16 px, 1.45–1.6 satır yüksekliği |
| Meta ve ikincil bilgi | Bricolage Grotesque, 13–14 px |

Fontsource üzerinden yerel font dosyaları ve Türkçe karakter desteği korunur. Dashboard'da daha rahat harf aralığı ve sade metin hiyerarşisi kullanılır. Serif italik yalnız büyük editoryal vurgu için ayrılır. Tarih, sayaç ve puanlarda gerektiğinde tabular rakamlar kullanılır.

## Yerleşim ve navigasyon

- 4 px tabanlı boşluk ölçeği (4, 8, 12, 16, 24, 32, 48, 64). Birbiriyle ilgili öğeler yakın, bağımsız bölümler aralıklı durur.
- Masaüstünde sol navigasyon, ana kolonda sayfa başlığı ve araçlar, okunabilir yönetilebilir genişlikte içerik. Gerekirse ilan detayını ayrı sağ panelde veya bağımsız sayfada sun.
- M3.3 ana navigasyonu Genel bakış, İlanları keşfet ve Kaynak rehberi bağlantılarından oluşur. Son ilanlar panoda kalır. İlan başlığı bağlantısının tıklanabilir alanı kartı kapsar ve klavye odağı kart çevresinde görünür.
- Tasarlanan navigasyon başlıkları Keşfet, Kaydedilenler, Başvurularım, Kaynaklar ve Profil. Bildirimler hazır olduğunda anlamlı bir erişim noktası eklenebilir. Yalnız uygulanan özellikler için etkin bağlantı göster.
- Aktif navigasyon için pastel lavanta zemin, koyu metin ve açık etiket kullan. Sidebar daralırsa ikonun erişilebilir adı ve etiketleri korunur.
- Mobilde tek kolon, üst başlık ve erişilebilir açılır navigasyon. Filtreler açılır panelde, sonuçlar tam genişlikte. Tablo bilgilerini dar ekranda okunabilir satır gruplarına dönüştür.
- Kenar boşlukları masaüstü 32–56 px, mobil 16–20 px. Aynı görünümde hizalama çizgileri tutarlı olsun. 320, 390, 768, 1024 ve 1440 px genişlikleri kontrol et.

## Bileşenler ve profesyonel ilan listesi

- Birincil düğme erik zemin ve krem metin. İkincil düğme açık zemin ve erik sınır. Hover, klavye odağı, disabled ve loading durumları belirgin olmalı.
- Dashboard yüzeyleri sade, ince sınırları ve 8–12 px köşe yarıçapları olan bileşenlerle kurulur. Yoğun gölgeler, dekoratif kart yığınları ve ağır gradientler kullanılmaz.
- Keşfet ekranında arama çubuğu, filtre grubu, etkin filtreler, sonuç adedi ve sıralama. Sayfa numarası veya devam yükleme gerçek API davranışına uymalı.
- İlanlar öncelikle dikey liste satırlarında sunulur. Başlık, şirket, şehir, çalışma biçimi, seviye, kaynak ve son doğrulama bilgisi okunabilir sırayla. İzinli olduğunda kaydet ve kaynak bağlantısını aç. Tıklanabilir alanlar iç içe yerleştirilmez.
- İlan detayında kaynak atfı ve özgün başvuru bağlantısı görünür. Bilinmeyen alanı “Belirtilmemiş” olarak göster. Demo ve gerçek kayıtları karıştırma.
- Başvuru takibinde gerçek durumlar metin etiketleriyle gösterilir. Pastel yüzeyler yardımcıdır; renklerin anlamı metinle tekrarlanır. Manuel kayıt eylemi kullanıcı tarafından girilmiş bağlantıyı otomatik çekmez.
- Boş sonuç, bağlantı hatası, izin nedeniyle kullanılamayan kaynak, kapanmış ilan, loading ve başarı durumları ayrı metin ve işlevsel sonraki adım içerir. Sahte ilan, sahte metrik ve işlevsiz kontrol eklenmez.

## Erişilebilirlik ve hareket

WCAG 2.2 AA hedeflenir. Normal metinde 4.5:1, büyük metinde 3:1, anlam taşıyan grafik ve kontrol sınırlarında 3:1 kontrast hedefi. Görünür klavye odağı, skip link, mantıklı başlık sırası, form etiketleri, anlaşılır hata mesajları ve durum duyuruları kullan. Dokunma hedefleri en az 44 px önerilir. Metin yüzde 200 büyütüldüğünde taşma olmamalı.

Geçişler 120–180 ms ile sınırlı tutulur. M1 giriş animasyonunun 420 ms süresi yalnız ilk editoryal giriş içindir. Sürekli dönen radar efekti yoktur. prefers-reduced-motion uygulanır. Gerçek sistem durumu ve güncellenme zamanı ekran okuyucuya iletilir.

## Uygulama ve kabul

Mevcut M1 renk değişkenleri frontend/src/index.css içinde yer alır. Dashboard geliştirmesinde aynı tokenları genişlet, tekrar eden bileşenleri ihtiyaç ortaya çıktığında paylaş. Bu belge ilerideki ekranlar için yön belirler; uygulanmamış bileşenler mevcut ürün özelliği olarak sunulmaz.

Her yeni ekran için gerçek veri veya etiketli sentetik fixture ile masaüstü ve mobil önizleme al. Taşma, metin kontrastı, klavye erişimi, loading/empty/error ve kontrol davranışlarını test et. Harici referans kullanılmışsa referansın hangi tasarım ilkesine ilham verdiğini belgele.

## M4.1 giriş ve hesap

Giriş ekranı masaüstünde solda Bricolage Grotesque ve Fraunces başlık, sağda lavanta zeminli özgün radar ve kullanıcı işareti kullanır. Mobilde metin ve giriş eylemi görselden önce gelir. Kimlik bilgileri yalnız sağlayıcı ekranına girilir. Pano ve rehber anonim kalır. Ana menü oturum durumuna göre Giriş yap veya Hesabım sunar. Hesap ekranı oluşturma tarihini ve yerel çıkış eylemini gösterir. Oturum bilgileri hatalarda veya süre dolduğunda kaldırılır.

## M4.4 takip arayüzü

Başvurularım panosu geniş ekranda üç, tablette iki sütun kullanır. Mobilde liste ilk görünümdür. Her iki görünümde durum metinli seçim alanıyla değişir. Sürükleme gerekmez. Renklerin yanında durum ve adet belirtilir. Yalnız son başvuru tarihi girilen planlarda yedi günlük yaklaşan süre bilgisi gösterilir. Demo etiketleri kartlarda korunur. Özel notlar kartlara basılmaz. Düzenleme penceresinde formdan çıkış ve silme ayrı onaylara sahiptir.
