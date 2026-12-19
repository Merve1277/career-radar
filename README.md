# CareerRadar

Türkiye’de teknoloji kariyerine başlayanların staj ve iş ilanlarını tek yerde karşılaştırıp başvurularını izleyebileceği bir uygulama.

**Durum** — Ürün keşfi ve mimari planlama. Henüz çalıştırılabilir uygulama, bağlı veri kaynağı veya kurulum komutu yok. Aşağıdaki kararlar öneridir.

## Belgeler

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

İlk gösterim sentetik verilerle yapılacak. Canlı kaynakların kullanım ve yeniden yayımlama izinleri ayrı ayrı doğrulanacak. Uygulamaya geçiş kullanıcı onayını bekliyor.
