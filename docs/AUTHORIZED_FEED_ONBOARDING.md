# İşveren onaylı veri aktarımı · Sürüm 1

Bu belge bağlantı kurmaz. Pilot ve yayın ayrı onay ister. [İzin talebi taslakları](PERMISSION_REQUESTS.md) henüz gönderilmedi. Kişisel takip kayıtları hiçbir koşulda kaynak akışına aktarılmaz.

## Yayından önce kabul dosyası

Her işveren ve dağıtım kanalı için tekil sourceCode, yetkili unvanı, doğrulanmış kurum alan adı, izin belgesi referansı ve sürümü, geçerlilik başlangıcı ve sonu, kapsanan tüzel kişiler, iletişim ve iptal kanalı kaydedilir. Sözleşme ve sırlar depoya konulmaz. ATS sağlayıcısının teknik onayı işveren onayını tamamlar.

Her eylem için izinli, yasak veya belirsiz kararı ile kanıt kaydet. Belirsiz ve süresi dolmuş izinler kapalıdır.

|Eylem|İstenecek kapsam|
|---|---|
|Otomatik alma|Yetkili adres, aktarım şekli, saat, günlük ve dakikalık kota, ücret, sürüm|
|Saklama|Alan listesi, önbellek süresi, kalıcı saklama, yedeklerin silinme süresi|
|Gösterim|Başlık, özet veya tam metin, hedef kitle, logo hakkı, atıf ve özgün başvuru bağlantısı|
|Eşleştirme|Yalnız iç kullanım, izinli alanlar, profil verisi paylaşılmaması|
|Bildirim|Uygulama içi kısa metin, bağlantı, kullanıcı tercihi ve iptal süresi|
|Düzeltme ve silme|Kapanış kanalı, gecikme hedefi, geri çekme, sorumlu birim|

## Taşıma biçimleri

- CSV dosyası UTF-8, virgül, başlık satırı ve RFC 4180 alıntılama kurallarını kullanır. Boş alan bilinmiyor demektir. Diziler hücre içinde JSON dizisidir. Formül çalıştırma yoktur. Dışa aktarımda elektronik tablo formül başlangıçlarını güvenli metne çevir.
- JSON nesnesi schemaVersion, sourceCode, batchId, generatedAt, mode, records ve isteğe bağlı nextCursor taşır. mode yalnız SNAPSHOT veya DELTA olabilir. CSV için aynı üst veriler ayrı bildirim dosyasında, ayrıca satır sayısı ve dosyanın SHA-256 özetiyle iletilir.
- ATS için işverenin açtığı pano kimliği ve yetkilendirdiği XML/JSON uç noktası gerekir. Anahtar ayrı sır deposunda salt okunur olmalı. XML dış varlıkları ve DTD kapalı olmalı. Webhook kullanılırsa sağlayıcı imzası, zaman penceresi ve olay kimliği doğrulanır. Kurumca verilen HTTPS adresi dışında indirme, yönlendirme, ilan sayfası veya PDF taraması yapılmaz.

## Ortak kayıt

Zorunlu alanlar externalId (kaynak içinde değişmez metin), revision (artan tamsayı), updatedAt (saat dilimli ISO 8601), status (ACTIVE, CLOSED, UNKNOWN veya WITHDRAWN). Aktif ilanlarda institution, position ve announcementUrl zorunlu. Kapanış için kimlik, sürüm, zaman ve durum yeterlidir. Örnek tümüyle kurgusaldır.

```json
{
  "schemaVersion": 1,
  "sourceCode": "FIXTURE",
  "batchId": "sample-01",
  "generatedAt": "2026-12-01T09:00:00+03:00",
  "mode": "DELTA",
  "records": [{
    "externalId": "announcement-1/position-2",
    "revision": 1,
    "updatedAt": "2026-12-01T08:45:00+03:00",
    "status": "ACTIVE",
    "institution": "Örnek Kurum",
    "position": "Yazılım Mühendisi",
    "announcementUrl": "https://example.org/fixture",
    "city": "Ankara",
    "deadline": "2026-12-31",
    "deadlineTime": null,
    "zone": "Europe/Istanbul",
    "qualificationCodes": ["0001"]
  }]
}
```

İsteğe bağlı alanlar applicationUrl, publishedAt, category, city, quota, employmentType, recruitmentType, opensOn, deadline, deadlineTime, zone, examOn, interviewOn, education, degrees, qualificationCodes, kpssType, kpssYear, minimumScore, requirements ve documents. Dizi alanları degrees, qualificationCodes ve documents. Tarihler YYYY-MM-DD, saat HH:mm. Saat varsa tarih ve IANA bölgesi gerekir. Duyuru ve başvuru URL'leri ayrı doğrulanır. Kaynakta olmayan tarih, şehir, KPSS veya diploma koşulu türetilmez. Kişi verisi, başvuru evrakı veya özel not kabul edilmez.

## Pilot sırası

1. İzinleri hukuk ve ürün sorumlusu ile kaydet. Ücretsiz ve çevrimdışı örnek iste. Aktarım boyutu, zaman aşımı ve istek tavanı tanımlanmadan bağlantı açma.
2. Örneği yalıtılmış şemada doğrula. Hatalı satırı dış kimlik ve neden koduyla ayır. İçeriği günlükleme. Farklı kadroları duyuru numarasıyla birleştirme.
3. Kaynak ve externalId üzerinden tekilleştir. Aynı sürüm ve farklı içerik incelemeye gider. Daha eski sürüm yoksayılır. Sayfa imlecini yalnız başarılı işlem sonunda ilerlet. Eksik sayfa kapanış değildir. 429 ve Retry-After ile dur, erişim reddinde insan onayı bekle.
4. Ürün sahibinin ayrı onayıyla önce görünmez pilot çalıştır. Aynı dosyayı iki kez uygula. Tek kayıt, sıfır mükerrer bildirim, iptal ve düzeltmenin sözleşme süresinde işlenmesi, sıfır bütçe aşımı ve hesap izolasyonu zorunlu. Türkiye, junior ve teknoloji kapsamını [pilot ölçütleriyle](TURKIYE_SOURCE_STRATEGY.md) raporla.
5. İlk aktarımı bildirim başlangıcı olarak al. Yalnız yeni, izinli ve doğrulanmış açık ilanları kullan. İzin bitince alma, gösterim, eşleştirme ve bildirimleri durdur. Lisanslı içeriği sözleşme süresinde sil. Kullanıcının bağımsız not ve durum geçmişini koru.
