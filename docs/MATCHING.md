# Sana Özel · M5.4

## Kaynak sınırları

Oturum sahibi /matches sayfasından kendi profilini karşılaştırır. Hesap seçici yoktur. Üç ayrı görünüm kullanılır.

- Gerçek ilanlar yalnız yerel katalogda görünür, etkin, tarihi geçmemiş ve kaynak izni geçerli Jobicy kayıtlarıdır. Kaynak kapalıysa liste boş kalır. Belirsiz Türkiye kapsamı kontrol uyarısı üretir.
- Elle eklediklerim son tarihi geçmemiş veya tarihi bilinmeyen, PLANNED durumundaki kişisel kayıtlardır. Aynı katalog işinin takip kopyası eklenmez. Saat yoksa gün bitmeden kayıt düşmez.
- Demo sekmesi yalnız kullanıcının elle oluşturduğu, demo işaretli planları gösterir. Sentetik katalog öneri kaynağı değildir. Gerçek görünüm boşken demo sonuçları yerine konmaz.

Kişisel notlar, dil sınavı metni, adayın sayısal puanı ve kimlik verileri sonuç DTO'suna eklenmez. Profil başka bir sunucuya gönderilmez. Karşılaştırma anlık yapılır. Sonuçlar profil değiştiğinde sonraki okumada yenilenir.

## Karar kuralları

1. Türkçe harfleri, noktalı ve noktasız i biçimlerini, Unicode birleşik karakterlerini, tire ve boşlukları arama için normalleştir. Özgün veriyi değiştirme. Java ve JavaScript ayrı terimlerdir. JS ve JavaScript, Node.js ve NodeJS, K8s ve Kubernetes, Postgres ve PostgreSQL gibi takma adları birleştir.
2. Başlık, kaynak becerileri ve ilandaki teknoloji ifadelerini profil ile karşılaştır. Manuel kayıtta yalnız başlık ve ek koşullar taranır. Metinde geçen terim bir zorunluluk sayılmaz. Profilde yazmayan beceriye sahip olunmadığı sonucuna varılmaz. Olumsuz ifadeler, bağlam ve eş anlamlıların tamamı çözümlenmez.
3. Rol ifadesi, varsa şehir, çalışma düzeni, deneyim etiketi, istihdam türü ve bilinen sektör ayrı değerlendirilir. Uzaktan çalışma şehir kanıtı değildir. Başlangıç düzeyi yeni mezun koşulunu kanıtlamaz. Kıdem farkı bir tercih farkıdır. Kaynakta bulunmayan sektör veya deneyim uydurulmaz. Manuel sektör için kamu, banka ve savunma kategorileri kullanılır. Genel özel sektör kaydından faaliyet alanı çıkarılmaz.
4. Puan türü ve sınav yılı karşılaştırılabiliyorsa KPSS puanı ondalık olarak tabanla karşılaştırılır. Eşitlik yeterlidir. P3 ve KPSS P3 aynı tür kabul edilir. Yıl veya tür eksik ya da farklıysa puan karşılaştırılmaz. Adayın başka sınav sonucuna sahip olmadığı varsayılmaz.
5. Eğitim düzeyi ve bölüm adında açık eşleşme gösterilir. Bölüm listesinde virgül, noktalı virgül veya satır sonu ayraçtır. Nitelik kodlarının birlikte mi alternatif mi geçerli olduğu tahmin edilmez. Kodların profilde bulunması belge veya denklik teyidi değildir. Dil sınavı bilgileri özel kayıt olarak saklanır. Dil koşulları, ek belgeler ve denkliğin doğrulanması kullanıcıya kalır.
6. Önce bilinen taban puanı farkı olmayanlar, ardından açık ilişki bulunanlar, daha çok ortak teknoloji ve örtüşen tercih içerenler sıralanır. Eşitlikte kaynak sırası korunur. Rol, ortak beceri, sektör, bölüm, kodlar veya karşılanan taban puan ilişki sinyalidir. Yalnız sınav yılı, puan türü veya eğitim düzeyi yeterli değildir. Yüzde ya da resmî uygunluk kararı üretilmez. Belirsiz kayıtlar listede kalır.

## Örnekler

|Kurgusal kayıt|Sonuç|
|---|---|
|P3 2024 taban 75, profilde aynı tür ve yılda 75|Bilinen puan şartı karşılanır. Diğer şartlar ayrı değerlendirilir.|
|Aynı sınavda 74,99999|Taban karşılanmaz. Kayıt görünmeye devam eder.|
|2024 tabanı ve profilde 2023 puanı|Karşılaştırma yapılmaz. Sınav yılı kontrol edilir.|
|İlanda JavaScript ve Docker, profilde JS|JavaScript ortak. Docker profilde listelenmiyor.|
|Jobicy uzaktan, Türkiye kapsamı belirsiz|Çalışma tercihi örtüşebilir. Türkiye’den başvuru ayrıca kontrol edilir.|

## Bildirim ve işletim

İlan bildirimleri açıldığında varsayılan davranış tüm yeni izinli fırsatlardır. Yalnızca ilgili fırsatlar ayrıca seçilebilir. Jobicy için doğrudan rol veya beceri örtüşmesi aranır. Koşulların belirsizliği tek başına eleme sebebi değildir. Boş profilde ilgili bildirim gelmez. Filtreyi değiştirmek izleme başlangıcını değiştirmez veya geçmiş ilanları bildirmez. Tekrarlı aktarım hesap ve iş benzersizliğini korur. Takvim hatırlatmaları bağımsızdır.

Karşılaştırmalar sunucuda mevcut görünür kayıtlar üzerinde yapılır. Canlı kaynak isteği veya dış model çağrısı yoktur. Büyük katalogda toplu profil okuma, sayfalama ve eşitleme işlem süresini ölçme gerekecektir. Çok kullanıcılı üretim yükü test edilmedi.

## Doğrulama

Backend için ./mvnw -o -B clean verify ve frontend için npm run typecheck, npm test, npm run build kullanılır. Ayrı test veritabanı ile sentetik hesaplar gereklidir. MatchEngineTest eşik, Türkçe ve takma adları kapsar. IdentityIntegrationTest bildirim, tekrar, yetki, profil ve hesap izolasyonunu sınar. Yerel sentetik hesapta KPSS alanlarını kaydedin, bir planı demo işaretleyin, /matches içinde Demo sekmesini açın. Gerçek ilanlara geçince demo kaydı görünmemelidir.
