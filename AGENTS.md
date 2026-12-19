# CareerRadar çalışma kuralları

- Kullanıcıyla Türkçe iletişim kur. Kararları, tamamlanan işleri, hataları ve sonraki adımları açık Türkçeyle anlat. Kaynak kodu, teknik tanımlayıcılar, dosya adları ve commit mesajları İngilizce olsun.
- İlk aşama yalnızca planlamadır. Kullanıcı onay verene kadar uygulama kodu, proje iskeleti, migration veya altyapı dosyası oluşturma.
- Çalışmadan önce depo kökünü ve git status çıktısını kontrol et. Mevcut dosyaları ve kullanıcı değişikliklerini koru. İlgisiz değişiklikleri geri alma.
- Önce README.md ve ilgili docs belgelerini oku. Kapsam, sözleşme veya veri modeli değişirse ilgili belgeleri aynı çalışmada güncelle.
- Tek Spring Boot uygulamasını ve modül sınırlarını koru. Başka modülün repository katmanına erişme. Şema değişikliklerini sürümlü Flyway migration ile yap.
- Yalnızca izin kapsamı kayıtlı kaynakları kullan. Kimlik doğrulama, erişim kısıtı veya kota aşma yöntemleri kullanma. Testlerde sentetik veri kullan ve kullanıcıya görünen demo kayıtlarını etiketle.
- Gizli bilgileri ve kişisel verileri depoya, test örneklerine veya günlüklere yazma. Kullanıcıya ait işlemlerde sahipliği sunucuda doğrula.
- Değişiklikle ilgili testleri çalıştır. Çalıştırılamayan kontrolleri ve kalan riskleri açıkça bildir. Henüz kurulum veya test komutu yok.
