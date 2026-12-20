# M3 kalite raporu · 20 Aralık 2026

## Kapsam ve kanıtlar

Yalnız sentetik katalog kullanıldı. İki kaynaktaki 20 satır 17 benzersiz ilan ve 7 staj ilanı üretti. Jooble kapalı kaldı. [Kurum rehberi doğrulaması](SOURCE_VERIFICATION.md) ayrı kaydedildi.

[Açılış](screenshots/m3/landing.png) · [Pano](screenshots/m3/dashboard.png) · [Keşif](screenshots/m3/discovery.png) · [Mobil filtreler](screenshots/m3/filters.png) · [Mobil detay](screenshots/m3/detail.png) · [Tablet rehberi](screenshots/m3/directory.png)

## Regresyon

Java 17 ve PostgreSQL 17 ile 91 Maven testi, Node 24 ile 27 Vitest testi geçti. Tip kontrolü ve üretim derlemesi başarılı. Komutlar [README](../README.md) içinde.

Yerel Chrome ve Playwright Core 1.66.1 ile şu akışlar kontrol edildi.

- Açılıştan klavyeyle panoya, panodan detay ve keşfe, karttan Enter ile detaya geçiş. Panoya ve filtreli listeye dönüş.
- SQL araması, İzmir, staj seviyesi, staj istihdamı ve hibrit birleşiminde iki ilan. Başlık sıralaması, tek kayıtlık sayfalarda ileri, geri, yenileme ve doğrudan adresle erişim.
- Sonuçsuz arama, geçersiz sıralama, aralık dışı sayfa, yükleme, bulunamayan ilan ve 503 ardından tekrar deneme. Rehberde kategori ve ad araması, sıfırlama ve bağlantısız kurumlar.
- Keşif, detay ve rehberde 1440, 1024, 768, 390, 360 ve 320 piksel genişliklerde yatay taşma kontrolü. Mobil menüde Escape, odağın düğmeye dönüşü, kart ve atlama bağlantısı odağı doğrulandı.
- axe-core 4.14.1 ile 1440, 768 ve 390 pikselde açılış, pano, keşif, filtreli keşif, detay ve rehber tarandı. Görünür ad ile erişilebilir ad uyuşmazlıkları (WCAG 2.5.3) ve giriş animasyonu sırasında geçici düşük kontrast (1.4.3) düzeltildi. 18 son taramada otomatik ihlal bildirilmedi. Fiziksel cihaz, VoiceOver ve diğer tarayıcı motorları sınanmadı. Otomatik tarama tek başına WCAG uygunluğu kanıtlamaz.

## Kesinti ve kurtarma

Geçici PostgreSQL örneğinde yalnız test veritabanına bağlantılar durduruldu. Readiness, pano, ilan arama ve rehber 503 döndürdü. API yanıtları SQL veya istisna ayrıntısı içermedi. Erişim geri açılır açılmaz yapılan ilk deneme zaman aşımına uğradı. Tekrarda readiness yaklaşık 2,5 saniyede 200 oldu ve aynı sekmede tekrar deneme başarılı oldu. Bu süre garanti değildir. Ayrı Spring Boot işlemi durdurulup yeniden başlatıldığında da hata görünümünden aynı sekmede panoya dönüldü. Kullanıcı veritabanı durdurulmadı.

## Arama ölçümü

Geçici PostgreSQL 17 örneğinde 17 ilana 25.000 sentetik ilan eklendi. Yeni kayıtlar iki şehir, iki çalışma biçimi, staj seviyesi ve Java/SQL etiketleri içeren tek kaynaklı kayıtlardı. ANALYZE sonrasında her sorgu için bir ısınma ve 10 ardışık yerel HTTP isteği ölçüldü. Sayfa boyutu 20. Süreler milisaniye cinsinden medyandır.

| Arama | Toplam | Önce | Sonra |
|---|---:|---:|---:|
| İlk sayfa | 25.017 | 65,25 | 44,50 |
| SQL, İzmir, hibrit, staj seviyesi ve istihdamı, page=5 | 4.168 | 72,00 | 40,00 |
| page=1200 | 25.017 | 66,75 | 49,40 |
| Eşleşmeyen metin | 0 | 40,70 | 44,75 |

EXPLAIN (ANALYZE, BUFFERS) geniş taramada listings üzerinde sıralı okuma, kaynak kodu ve ilan kimliği indeksleri, tekilleştirme için disk sıralaması ve sonuçta top-N sıralaması gösterdi. Önce toplam ve veri sorguları tekilleştirmeyi iki kez yapıyordu. Pencere sayımıyla dolu sayfalarda bu işlem bire indi. Filtreli planda yaklaşık 4,7 MiB geçici disk kullanımı sürdü. Detay seçimi jobs_pkey ve listings_job_active indekslerinden yararlandı. Bu dağılımda yeni indeks eklenmedi. Boş arama hızlanmadı. Çok kullanıcılı yük, uzun süreli kararlılık ve üretim dağılımı ölçülmedi.

## Güvenlik

npm audit bulgu bildirmedi. Maven ile çözümlenen 92 paket ve sürüm OSV toplu sorgusunda bilinen eşleşme döndürmedi. Gitleaks 8.24.3 ve yerel desen kontrollerinde gerçek sır saptanmadı. Bu kontroller bilinmeyen açıkları dışlamaz. Rehberde 26 bağlantının HTTPS, yeni sekme ve noopener noreferrer özellikleri doğrulandı. Sunucu yalnız belgelenmiş kod ve adres çiftiyle eşleşen hedefi döndürür. Arama parametreleri sunucuda sınırlandırılır ve sıralama sabit seçeneklerden oluşturulur.
