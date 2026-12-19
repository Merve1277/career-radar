# Uygulama yol haritası

Her aşama tek geliştiricinin bağımsız doğrulayabileceği bir teslimdir. Süre tahminleri yerine çıkış ölçütleri kullanılır. İlk aşama kullanıcı onayından sonra başlar.

## M1 — Tekrarlanabilir geliştirme ortamı

Java ve Spring Boot için uyumlu desteklenen sürümleri seç ve sabitle. Maven Wrapper, React/TypeScript/Tailwind, PostgreSQL, Flyway, Docker Compose ve CI kur. Ürün özelliği ekleme.

**Kabul** — Temiz kopyada belgelenmiş tek komutla ortam açılır. Arayüz yüklenir. Readiness veritabanı bağlıyken 200, bağlantı kesildiğinde 503 döner. İkinci açılışta migration tekrarlanmaz. CI derleme, tip kontrolü ve temel testleri geçirir.

## M2 — Sentetik katalog ve veri toplama

Katalog şemasını, iki yerel adaptörü, zamanlayıcıyı ve tekilleştirmeyi kur. Bu sırada izinli canlı kaynak adaylarını değerlendir.

**Kabul** — PostgreSQL Testcontainers üzerinde her biri 10 kayıt içeren iki kaynakta üç ortak ilan 17 sonuç verir. İkinci tarama sayıyı değiştirmez. Farklı başvuru kimlikleri korunur. İki eşzamanlı tetiklemeden biri kilidi alır. Eksik sayfa ilan kapatmaz. İki başarılı taramada kaybolan kayıt pasifleşir. Sahte HTTP sunucusuyla 429, 403 ve zaman aşımı davranışı doğrulanır.

## M3 — Arama ve detay

Herkese açık API ve Türkçe arayüzü bağla. API örneklerini sözleşme testlerine dönüştür.

**Kabul** — Tarayıcı testinde İzmir, hibrit ve staj filtreleri doğru kayıtları döndürür. İstanbul, İzmir ve ı harfi için arama testleri geçer. Boş sonuç ve servis hatası farklı görünür. Demo etiketi liste ve detayda görünür, dış başvuru kapalıdır. Akış klavyeyle ve 360 piksel genişlikte tamamlanır.

## M4 — Hesap ve takip

Tek OIDC sağlayıcısını seç. Profil, takip ve hesap silmeyi ekle.

**Kabul** — İki test hesabı birbirinin verisini okuyamaz veya değiştiremez. Eksik CSRF belirteci 403 döndürür. Yinelenen PUT tek takip oluşturur. Kapanan ilan takipte kalır. Silinen hesabın oturumu geçersizdir, kişisel satır sayısı sıfırdır. Ortak katalog korunur.

## M5 — Eşleşme ve bildirim

Puanlamayı, açıklamaları ve zamanlanmış bildirim taramasını tamamla.

**Kabul** — Birim testleri boş tercih, eksik alan, 64 puanlık mimari örneği ve 69/70 sınırını kapsar. Ortak becerisi olmayan, bildirimleri kapatan veya ilan yayımlandıktan sonra katılan üyeye bildirim gitmez. Aynı iş yeniden çalışınca tek bildirim kalır. Normal yükte uygun ilan 20 dakika içinde görünür.

## M6 — Pilot ve canlıya geçiş

**Demo kabulü** — Beş kişilik kullanılabilirlik testinde ürün belgesindeki hedef karşılanır. 2 CPU ve 4 GB RAM referans ortamında 10.000 sentetik ilanla 10 eşzamanlı okuyucunun 5 dakikalık arama testinde p95 hedefi 500 ms altıdır. Sonuçları ve test verisini kaydet. Bunlar henüz ölçülmemiş hedeflerdir.

**Canlı kabulü** — En az bir kaynak için yazılı izin kapsamı ve örnek sözleşme testi, gizlilik incelemesi, TLS, yedekten geri yükleme, önceki imaja dönüş ve kaynak kesintisi alarmı doğrulanır. İzin geri çekilince ilgili içerik görünmez. İki bağımsız izinli kaynak doğrulanana kadar çok kaynaklı sürüm yalnızca demo olarak sunulur.

## Karar bekleyen konular ve riskler

| Konu | Karar zamanı | Güvenli varsayım |
|---|---|---|
| Türkiye’ye uygun ilan hacmi ve kullanım hakları | M2’de araştır, M6’da doğrula | İzin yoksa demo sürdürülür |
| Aynı pozisyonun farklı URL’lerle yayımlanması | M2 | Yanlış birleştirmeyi azaltmak için ayrı göster |
| OIDC sağlayıcısı ve barındırma maliyeti | M4 öncesi | Tek sağlayıcı, tek sunucu. Kesintisiz hizmet garantisi yok |
| Saklama, yedekler, yurt dışı aktarım ve silme | Gerçek kullanıcı verisi alınmadan | Sentetik hesaplarla test et |
| Bildirim eşiği ve filtre öncelikleri | Pilot sonrası | Kullanıcı geri bildirimiyle yeniden değerlendir |
