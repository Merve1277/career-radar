# M5.0 · Gerçek ilan verisi için hazırlık

> **M5.0.2** — [M5.0.2 yerel katalog doğrulaması](LOCAL_LIVE_CATALOG.md) tamamlandı. Önceki araştırma kararları tarihsel kayıttır.

> [Jobicy yerel pilotu](JOBICY_PILOT.md) tamamlandı. Dört çağrı hakkı tükendi. Aşağıdaki hazırlık kararları pilot öncesine aittir. Yeni istek izni yoktur.

**Karar · 22 Aralık 2026** — Türkiye için ilk kontrollü deneme adayı Jooble TR. Canlı istek bütçesi şu anda **0**. Canlı erişim için onaylanmış dış kaynak sayısı **0**. Bu incelemede dokümantasyon, kullanım koşulları ve kurumların yayın kanalları incelendi. İlan API’leri, RSS içerikleri ve aday işlemleri çağrılmadı. Güncel ilan sayısı, gerçek yanıt biçimi veya Türkiye kapsaması ölçülmedi.

[Kaynak envanteri](JOB_SOURCES.md) · [Entegrasyon planı](SOURCE_INTEGRATION_PLAN.md) · [Bağlantı denetimi](SOURCE_VERIFICATION.md) · [İşletim](INGESTION_OPERATIONS.md) · [Yol haritası](ROADMAP.md)

## Karar özeti

| Sıra | Aday ve yöntem | Türkiye açısından gerekçe | İlerlemek için gereken kanıt |
|---|---|---|---|
| 1 | Jooble TR, tek seferlik REST araması | Türkiye’ye özel erişim ve mevcut adaptör. Gerçek kapsama bilinmiyor. | Eski anahtarın iptali, yeni TR anahtarı, güncel API şartları, üç çağrı için yazılı kapsam ve kullanıcı onayı |
| 2 | Trendyol, ardından Insider One · Lever veya işveren feed’i | Türkiye teknoloji ekipleri için doğrudan işveren verisi. Trendyol kendi sayfasından Lever’a yönlendiriyor. | Pano ve bölge teyidi, dağıtım hakkı, sona erme ve geri çekme yöntemi |
| 3 | İŞKUR, Kariyer Kapısı, TÜBİTAK ve Savunma Kariyer | Yerel kamu, mühendislik ve yeni mezun kanalları. Kurum görüşmeleri paralel başlatılabilir. | Kurumsal veri protokolü, açık ilan kapsamı ve değişiklik/iptal bildirimi. O zamana kadar yalnız yönlendirme |
| 4 | Bankalar ve savunma işverenleri, Ankara Teknokent | Dönemsel sınav, staj ve aday programları. Genel arama sonuçları bunları eksik temsil edebilir. | İK tarafından sağlanan açık hedef kitleye uygun JSON/XML/CSV veya belgeli API. Öğrenci ve aday sistemleri kapsam dışı |
| 5 | Remotive RSS veya Public API | Uzaktan rollerde tamamlayıcı. Türkiye uygunluğu ve hedef kıdem hacmi belirsiz. | Agregatör kapsamı, önbellek ve bildirim şartları. Türkiye veya dünya geneli uygunluk kanıtı |
| 6 | SmartRecruiters iş ortağı kanalı, Greenhouse ve Ashby | Sadece anlaşmalı işverenler için ölçeklenebilir. Global erişim Türkiye kapsamı sağlamaz. | Yayın ortağı kabulü veya işverenin açık yetkilendirmesi |

Öncelik bir mühendislik değerlendirmesidir. Kurumun resmî kanalını bulmak, API’ye bağlanmak, veriyi göstermek, saklamak, eşleştirmek ve bildirim göndermek ayrı kararlardır. Bilinmeyen kapsam kapalı kalır. Tarih ve URL bir izin belgesinin yerini tutmaz.

## Güncel sağlayıcı belgeleri ve kullanım sınırları

### Jooble Türkiye

[TR yayıncı portalı](https://tr.jooble.org/api/about) · [REST sözleşmesi ve kota](https://help.jooble.org/en/support/solutions/articles/60001448238-rest-api-documentation) · [Bağlantı ve API koşulları](https://help.jooble.org/en/support/solutions/articles/60000922689-how-to-connect-to-the-jooble-rest-api-after-receiving-the-key) · [Genel koşullar](https://tr.jooble.org/info/terms)

| İşlem | Belgelenen kapsam | CareerRadar kararı |
|---|---|---|
| Arama | Ülke başına ayrı anahtar, bölgesel sunucu, JSON POST. keywords ve location zorunlu. page 1’den başlar. ResultOnPage sayfa boyutudur. Ücretsiz plan ülke/anahtar başına günde 100 çağrı, sıfırlama 00.00 UTC. | TR anahtarının verildiği alan ve hesap kotası sağlayıcıyla teyit edilecek. Canlı deneme henüz yok. |
| Gösterim | TR portalı sorgu yanıtının yayıncının sitesinde kendi tasarımıyla sunulmasını tarif eder. Bağlantı rehberi ayrıca API koşullarına uymayı ister. Genel site koşulları otomatik erişimi kısıtlar. | CareerRadar için geçerli API şartlarının tam metni ve onaylanan alanlar alınmadan yayın yok. Site taraması yapılmaz. |
| Atıf | link Jooble ilanına gider. source özgün kanal bilgisidir. Zorunlu logo, yerleşim ve metin biçimi kesinleşmedi. | Jooble adı, varsa özgün kaynak ve değiştirilmemiş bağlantı önerilir. Bağlantıyı işverenin doğrulanmış resmî adresi diye sunma. |
| Saklama ve takip | Sayısal TTL, ilan kimliği veya URL’yi yer imine kaydetme, kalıcı arşiv, yeniden dağıtım ve silme şartları açık belgelerde teyit edilemedi. | Hiçbir canlı alan katalog, profil, kayıtlı ilan, başvuru, fixture, günlük, ekran görüntüsü veya yedeklere girmez. Yalnız izin verilirse süreç belleğinde kısa değerlendirme. |
| İzleme ve bildirim | Kullanıcı sorgusundan bağımsız periyodik arama, eşleştirme, e-posta ve uygulama bildirimi için yetki teyit edilmedi. | Hepsi kapalı. Arama yetkisi bunları otomatik olarak kapsamaz. |

### Remotive

[Public API](https://remotive.com/remote-jobs/api) · [Resmî teknik belge](https://github.com/remotive-com/remote-jobs-api) · [RSS paylaşım şartları](https://remotive.com/remote-jobs/rss-feed) · [Genel koşullar](https://remotive.com/terms-of-use)

- Public API belgelerinde category, company_name, search ve limit ile okuma tanımlı. Günde en çok dört çağrı öneriliyor, dakikada ikiden fazlası engellenebiliyor. Public API sonuçları 24 saat gecikmeli. Bu sayılar RSS için bağımsız bir kota teyidi sağlamaz.
- RSS açıklaması geliştiricinin kendi uygulamasında paylaşımı açıkça ele alıyor. RSS ve API için her ilanda Remotive adı ve özgün Remotive URL’si gerekli. Üçüncü taraf ilan sitelerine gönderim kısıtlı. Public API ilanlarını görmek için kayıt veya e-posta istenemez.
- Genel koşullar site içeriğinin kopyalanması, otomatik erişim ve yeniden dağıtımına kısıt getirir. Üye içeriği alınmaz. Çok kaynaklı CareerRadar’ın izinli kendi uygulaması kapsamına girdiği, önbellek süresi, kişisel referans ve bildirim hakları yazılı netleşmeden iki kanal da kapalı. Onay gelirse tek kanal seçilir.
- candidate_required_location Türkiye veya dünya çapında çalışma uygunluğunu açıkça desteklemelidir. EMEA, Avrupa, uzaktan çalışma veya Türkiye saat dilimi tek başına yeterli değildir. İşverenin çalışma izni ve ikamet koşulları ayrıca incelenir.

## Kurum ve altyapı bazında matris

Aşağıdaki 33 kod V3 envanterinin tamamıdır. Veritabanında **23 MANUAL_ONLY**, **8 PERMISSION_REQUIRED**, **2 UNVERIFIED**. Hepsi kapalı. İki dahili demo bu sayıya dahil değildir. M yalnız kullanıcının kaynak sayfasını açması, İ izin gerektiren aday, B kariyer kanalı belirsiz anlamındadır. M ve B satırlarında açık API, RSS veya yeniden dağıtım lisansı doğrulanmadı. Bu sonuç, özel bir kurum anlaşmasının imkânsız olduğu anlamına gelmez. İzin gelene kadar hiçbir satır için otomatik toplama, arşivleme veya bildirim yoktur.

Kurum bağlantıları envanterden gelir. 22 Aralık incelemesinde özellikle yetki ve yöntem araştırıldı. Tüm bağlantıların erişilebilirliği yeniden ölçülmedi. [Önceki HTTP denetimindeki](SOURCE_VERIFICATION.md) geçici hatalar kaynak iptali olarak yorumlanmadı. B satırındaki bağlantılar sadece kurum kimliği içindir.

| Kod ve kurum | Durum | Kanal, sınırlama ve olası sonraki adım |
|---|---|---|
| `AKBANK` · [Akbank](https://kariyer.akbank.com/shared/advert-list) | M | Kariyer duyuruları ve genç yetenek programları. İK’dan ilan kimliği ve son tarih içeren dağıtım akışı iste. |
| `IS_BANKASI` · [İş Bankası](https://www.isbank.com.tr/bankamizi-taniyin/iste-kariyer) | M | [İK ilan kanalı](https://ik.isbank.com.tr/is-ilanlari-listesi). Aday portalından ayrı bir yayın izni gerekir. |
| `ZIRAAT` · [Ziraat Bankası](https://www.ziraatbank.com.tr/tr/bankamiz/insan-kaynaklari/duyurular) | M | İnsan kaynakları duyuruları ve sınav ilanları. Başvuru kılavuzu ile son tarih ayrı alanlardır. |
| `GARANTI_BBVA` · [Garanti BBVA](https://kariyer.garantibbva.com.tr/) | M | [İşe alım süreci](https://kariyer.garantibbva.com.tr/ise-alim-surecleri). Hesapla aday takibi veri feed’i değildir. |
| `VAKIFBANK` · [VakıfBank](https://www.vakifbank.com.tr/tr/bankamiz/hakkimizda/insan-kaynaklari/kariyer/bankacilik-ilanlari) | M | Bankacılık duyuruları. Sınav ve program belgeleri kopyalanmaz. İK ile duyuru aboneliği görüşülebilir. |
| `HALKBANK` · [Halkbank](https://kariyer.halkbank.com.tr/) | M | Kariyer bilgilendirmesi ve ayrı başvuru portalı. Kimlik ve doğrulama kodu ekranlarına erişilmez. Önceki TLS hatası açık. |
| `ALBARAKA` · [Albaraka Türk](https://albaraka.hrpeak.com/) | M | HRPeak aday sayfası. Önceki HTTP 204 nedeniyle kanal içeriği ve işverenin dağıtım hakkı tekrar teyit edilmeli. |
| `ASELSAN` · [ASELSAN](https://www.aselsan.com/tr/kariyer) | M | [Başvuru kanalı](https://www.aselsan.com/tr/kariyer/basvuru). Yalnız kamuya açık rol üst verisi için kurum izni istenebilir. |
| `HAVELSAN` · [HAVELSAN](https://kariyer.havelsan.com.tr/) | M | [Alım süreci](https://www.havelsan.com/tr/alim-sureci) Kovan ve kariyer portalını açıklıyor. Aday sistemi entegrasyon izni vermez. |
| `ROKETSAN` · [ROKETSAN](https://kariyer.roketsan.com.tr/) | M | Kariyer portalı. Değerlendirme kodları ve oturumlar kapsam dışı. Yayın akışı için işveren teyidi gerekli. |
| `TUSAS` · [TUSAŞ](https://kariyer.tusas.com/) | M | Kariyer ve öğrenci programları. Genel başvuru tekil açık ilan olarak sayılmaz. |
| `STM` · [STM](https://www.stm.com.tr/tr/merak-ettikleriniz) | M | Kariyer SSS ve Savunma Kariyer yönlendirmesi. Doğrudan sayfa erişimi bu incelemede sınırlı. Platform ve işveren onayı ayrı. |
| `TURKCELL` · [Turkcell](https://kariyerim.turkcell.com.tr/genc-yetenek) | M | Genç yetenek programı. Dönem bilgisi ile başvuru bitişi karıştırılmamalı. |
| `TURK_TELEKOM` · [Türk Telekom](https://turktelekomkariyer.com.tr/) | M | [Kurum açıklaması](https://medya.turktelekom.com.tr/turk-telekom-da-ise-alimlar-tamamen-dijital/) aday sürecini anlatır. Portalın önceki TLS hatası açık. |
| `TRENDYOL` · [Trendyol](https://careers.trendyol.com/join-us) | İ | İşveren Lever yönlendirmesini belgeliyor. Doğru site, bölge ve alan bazlı izin alınmadan pano okunmaz. |
| `HEPSIBURADA` · [Hepsiburada](https://kurumsal.hepsiburada.com/tr/hakkimizda/kariyer) | M | Kurumsal kariyer sayfası. Önceki 403 aşılmamalı. İşverenden gönüllü dağıtım kanalı iste. |
| `CANONICAL` · [Canonical](https://canonical.com/careers) | M | Global işveren portalı. Greenhouse eşlemesi ve Türkiye’den çalışma uygunluğu kanıtlanmadı. |
| `INSIDER` · [Insider One](https://insiderone.com/open-positions/) | İ | İşveren pozisyon sayfası. Lever pano kimliği ve kullanım hakkı işverenden bağımsız olarak doğrulanmalı. |
| `OBSS` · [OBSS](https://obss.tech/en/new-graduates/) | M | Yeni mezun ve [CodeCamp](https://obss.tech/tr/codecamp/) programları. Program duyurusu ile istihdam ilanı ayrılmalı. |
| `ODTU_TEKNOKENT` · [ODTÜ Teknokent ATOM](https://www.atom.org.tr.odtuteknokent.com.tr/) | M | ATOM girişim ağı. Üye şirketlerin ilanları için şirket bazında izin gerekir. |
| `BILKENT_CYBERPARK` · [Bilkent Cyberpark](https://www.cyberpark.com.tr/kurumsal/hizmetler-icerik-8) | M | Kariyer merkezi iş birliği. Üniversite ve işveren hedef kitle kısıtlarını teyit et. |
| `HACETTEPE_TEKNOKENT` · [Hacettepe Teknokent](https://hacettepeteknokent.com.tr/tr) | B | Kurum sitesi. Doğrulanmış ilan kanalı bulunmadan bağlantı yayımlanmaz. |
| `ANKARA_TEKNOKENT` · [Ankara Teknokent](https://www.ankarateknokent.com/kariyer-portali/hakkinda) | İ | Üniversite öğrencilerine yönelik komisyon onaylı portal. Kurum ve firma onayı ile açık hedef kitle ayrı teyit edilmeli. |
| `MALATYA_TEKNOKENT` · [Malatya Teknokent](https://malatyateknokent.com.tr/malatya-teknokent/hakkimizda) | B | Firma rehberi ilan akışı değildir. Kararlı kariyer adresi gerekli. |
| `KARIYER_KAPISI` · [Kariyer Kapısı](https://kariyerkapisi.gov.tr/isealim) | M | [Kamu işe alım SSS](https://kariyerkapisi.gov.tr/sss). e-Devlet entegrasyonu aday içindir. Yalnız resmî veri protokolüyle ilerle. |
| `OSYM` · [ÖSYM](https://osym.gov.tr/) | M | [KPSS yerleştirme örneği](https://osym.gov.tr/kpss-20262-bazi-kamu-kurum-ve-kuruluslarinin-kadro-ve-pozisyonlarina-yerlestirme-yapmak-icin-adaylardan-tercih-alinmasi). Tercih dönemi, nitelik kodu ve kadro sıradan ilan gibi yorumlanmaz. |
| `YEREL_YONETIMLER` · [Yerel Yönetimler Genel Müdürlüğü](https://yerelyonetimler.csb.gov.tr/) | M | Belediye personel duyuruları. Geçmiş duyuru 404 verdi. Güncel adres ve düzeltme akışı için resmî protokol gerekli. |
| `ISKUR` · [İŞKUR](https://www.iskur.gov.tr/) | M | [e-Devlet hizmetleri](https://www.turkiye.gov.tr/turkiye-is-kurumu-iskur). Aday hizmeti ve özel istihdam yetkisi veri lisansı sağlamaz. Resmî paylaşım protokolünü sor. |
| `GREENHOUSE` · [Greenhouse Job Board API](https://docs.greenhouse.io/job-board.html) | İ | [Job Board API](https://docs.greenhouse.io/job-board.html) pano GET erişimi anahtarsız olabilir. Rate limit ve işveren paylaşım izni geçerli. Başvuru POST kapsam dışı. |
| `LEVER` · [Lever Postings API](https://github.com/lever/postings-api) | İ | [Postings API](https://github.com/lever/postings-api) yayımlanmış ilanlar için site bazlı JSON GET sağlar. US/EU alanı doğrulanır. Teknik görünürlük saklama veya bildirim izni sağlamaz. |
| `ASHBY` · [Ashby Job Postings API](https://developers.ashbyhq.com/docs/public-job-posting-api) | İ | [Job Postings API](https://developers.ashbyhq.com/docs/public-job-posting-api) kuruluşun kendi kariyer sitesi içindir. Yalnız isListed=true, teyitli pano ve işveren izni. |
| `JOOBLE_TR` · [Jooble Türkiye](https://tr.jooble.org/) | İ | Ülke anahtarlı REST araması. Onay ve kota için yukarıdaki Jooble kararı geçerli. |
| `REMOTIVE` · [Remotive](https://remotive.com/) | İ | Public API veya RSS. Atıf, geri bağlantı, görünürlük ve yeniden dağıtım koşulları yukarıda. |

### Envanter dışındaki ek kanallar

- [Savunma Sanayii Başkanlığı · Savunma Kariyer](https://www.ssb.gov.tr/proje/savunma-gelisim-savunma-kariyer) ortak savunma kanalı adayı. Kurumun proje kaydı arama dizininde görüldü, doğrudan sayfa bu kontrolde açılamadı. Yalnız platform ve ilan sahibi izinleriyle, açık ilanlar için. Onay yok.
- [TÜBİTAK Kariyer](https://kariyer.tubitak.gov.tr/) ve [ULAKBİM](https://ulakbim.tubitak.gov.tr/kariyer/) kamu teknolojisi için yönlendirme adayı. Başvuru sistemi yerine kurumca sağlanmış duyuru üst verisi ve düzeltme akışı istenebilir. Açık dağıtım yetkisi teyit edilmedi.
- [Bosch Türkiye](https://www.bosch.com.tr/kariyer/is-olanaklarimiz/) kendi iş arama portalına yönlendiriyor. [Öğrenci ve mezun kanalı](https://www.bosch.com.tr/kariyer/oegrenciler-ve-mezunlar/) yerel adaylar için anlamlı. Bu inceleme bir ATS pano kimliğini, açık pozisyonu veya yayın iznini doğrulamaz.
- [SmartRecruiters Job Board API](https://developers.smartrecruiters.com/docs/partners-job-board-api) gerçek bir dağıtım ortaklığı yoludur. İş ortağı anahtarı ve müşterinin o pano için satın aldığı yayınlar gerekir. [Posting API](https://developers.smartrecruiters.com/docs/posting-api) müşterinin kariyer sitesi kullanımını anlatır. Hiçbiri tüm Türkiye ilanlarını kullanma yetkisi vermez. Kayıt, ödeme veya ürün başvurusu yapılmadı.

## Mimari denetim

| Katman | Korunan davranış | Canlı kullanım öncesi eksik |
|---|---|---|
| Kaynak yetkisi | V3 kaynak envanteri, yapılandırma varsayılanı kapalı. JoobleConfiguration koşullu, JoobleSearchAdapter önce JOB_API, demo dışı, enabled, VERIFIED, permissionRef ve güncel reviewAt denetler. | Tek onay alanı farklı hakları ayırmaz. Arama, görünür alanlar, bağlantı, kimlik, cache, son kullanım, eşleştirme ve bildirim haklarını ayrı onayla. Hak bittiğinde okumayı ve ilgili verinin sunumunu da durdur. |
| İstek güvenliği | Sabit tr.jooble.org, yönlendirme yok, 5 sn bağlantı ve 20 sn okuma sınırı, 1 MiB JSON, gizlenmiş istek yolu, izleme devre dışı, anahtar yansıması ve tehlikeli JVM günlükleme kontrolü. | Sağlayıcı anahtarı URL yolundadır. Ağ geçidi, proxy, APM, hata raporu ve JVM dökümlerinde sızıntı kontrolü yap. Ham gövde, başlık, arama metni veya bağlantı kaydetme. |
| Kota | V4 ve JoobleQuotaRepository, PostgreSQL üzerinde kaynak ve UTC gününe göre atomik 80 istek tavanı. 401/403 kalıcı engel, 429 bekleme. Deneme çağrıdan önce sayılır. | 80 ürün tavanıdır, pilot izni değildir. Farklı servisler aynı anahtarı kullanıyorsa ortak harcama bilinmez. Ayrı, toplam üç çağrılık kalıcı ve eşzamanlı güvenli pilot sayacı olmadan çalıştırma. |
| Zamanlama | IngestionScheduler yalnız izinli sentetik kaynaklarda çalışabilir. V5 lease, eski worker yazma engeli, hata kodları ve kesintiden kurtarma korunur. | Jooble bir JobSearchAdapter. JobSourceAdapter tam taraması veya iki eksik tarama ile kapatma buraya taşınmaz. Otomatik sorgu için ayrı hak ve maliyet modeli gerekli. |
| Dönüşüm | JobNormalizer NFKC, boşluk ve Türkçe harf kurallarını kullanır. Jooble sonuçları geçici, ilan ve liste tablolarına yazılmaz. | Tam il adıyla yalnız Ankara, İstanbul ve İzmir kodlanır. İlçe, birden çok il, uzaktan ve çalışma hakkı tahmin edilmez. Şirketi eksik veya pozitif Long kimliğe uymayan tek kayıt tüm sayfayı reddedebilir. Gerçek kimlik aralığı ve zorunlu alanları teyit et. |
| Tekilleştirme | Katalogda kaynak ve dış kimlik, demo URL ve şirket kuralları geçerli. Aramada aynı sayfada tekrarlı kimlik reddedilir. | Pilot yalnız aynı kaynağın aynı kimliğini tek sayar. Başlık ve şirket benzerliğinden otomatik birleşim yok. Kalıcı kaynaklar arası eşleme ancak izin ve güvenilir kanonik kimlikle yapılır. |
| Sunum | VisibleJobs yalnız izinli, açık demo kayıtlarını seçer. Pano, kayıtlı ilan, takip başlangıcı ve kaynak etiketleri buna bağlıdır. | Canlıda ayrı salt okunur sonuç tipi ve görünüm gerekir. Demo kimlikleriyle birleştirme, sıfır sonucu demo ile doldurma, kişisel kayda otomatik aktarma veya eksik alan uydurma yok. |
| İşletim | Sentetik aktarım çalışma geçmişi, lease ve hata kodlu günlükler var. | Jooble pilotu için sadece toplam deneme, HTTP sınıfı, süre, kalan bütçe, doğrulama nedeni ve toplu kalite sayıları. 401/403, 429, veri sözleşmesi bozulması ve hak iptalinde durdurma testi. PII, ilan kimliği ve URL boyutlu metrik yok. |

### Anahtar durumu

22 Aralık 2026 incelemesinde uygulamanın beklediği JOOBLE_API_KEY çalışma kabuğunda, yerel .env içinde veya çalışan Compose backend ortamında tanımlı değildi. Erişilebilen GitHub depo sırları arasında Jooble adlı bir kayıt görülmedi. Compose tanımı bu anahtarı aktarmıyor. Kullanıcının harici gizli bilgi kasası veya sağlayıcı hesabı incelenmedi. Yeni anahtarın düzenlendiği, geçerli olduğu veya eskisinin iptal edildiği doğrulanamaz. Eski anahtarla değer karşılaştırması yapılmadı. Hiçbir anahtar yazdırılmadı veya denenmedi. Varlık kontrolü anahtarın yenilendiğini kanıtlamaz.

## Kontrollü Jooble TR pilotu

**Bugün yapılabilen** — JooblePilotReview ağ ve depolama bağımlılığı olmayan, Spring’e kayıtlı olmayan bir inceleme yardımcı sınıfıdır. Hazır ve doğrulanmış yanıtları değerlendirir. JoobleSearchAdapterTest yalnız loopback HTTP sunucusu, sahte yetki kaydı, taklit kota ve testte üretilen geçici değer kullanır. Üç sayfa sınırı sonuç incelemesi içindir. Gerçek çağrı tavanını uygulamaz. Canlı çalıştırıcı, kullanıma açık uç veya zamanlanmış görev eklenmedi.

Backend dizininde yalnız yerel sözleşme provasını çalıştırmak için:

```sh
./mvnw -B -Dtest=JoobleSearchAdapterTest test
```

**Onay sonrası öneri** — Tek operatör, tek TR anahtarı, tek UTC günü, en fazla **3 toplam deneme**, ardışık, aralarında en az 60 saniye. İlk yanıttan sonra devam kararı ver. Her istekte page=1 ve ResultOnPage=10. En çok 30 satır. Sayfa ilerletme, otomatik yeniden deneme, kullanıcı sorgusu, profil ve zamanlayıcı yok.

| Sıra | keywords | location | Amaç |
|---|---|---|---|
| 1 | yazılım stajyeri | İstanbul | Türkçe metin, staj ve temel sözleşme |
| 2 | junior java | Ankara | Teknoloji ve başlangıç kıdemi |
| 3 | yeni mezun yazılım | İzmir | Yeni mezun ve konum uygunluğu |

1. Her denemeden önce güncel hak, TR kapsamı, süre, yenilenmiş anahtar için güvenli sürüm referansı ve kalan kapasiteyi doğrula. Pilot sayacı operatör yeniden başlatsa da üçü aşmamalı. Tavan, onaylı hak, pilot bakiyesi ve ortak günlük bakiyenin en küçüğüdür. Ağ hatası da sayılır. Gece yarısı yeni pilot açılmaz.
2. İlk hata, zaman aşımı, 3xx, diğer başarısız HTTP, yetki belirsizliği, sızıntı şüphesi veya şema ihlalinde denemeyi bitir. 401/403 sonrasında rotasyon ve izin incelemesi, 429 sonrasında Retry-After ve UTC kotası incelemesi gerekir. Bekleme bitince kendiliğinden devam edilmez.
3. HTTP 200 ve JSON, boyut sınırı, totalCount ile jobs tutarlılığı, en fazla 10 sonuç, benzersiz ve geçerli kimlik, boş olmayan başlık ve şirket zorunlu. HTTPS, kullanıcı bilgisi ve özel port içermeyen tr.jooble.org/jdp/ bağlantısı beklenir. Yönlendirmeyi takip etme. Farklı fakat meşru olabilecek biçimlerde reddet ve sağlayıcıdan açıklama al. Gerçek yanıtı fixture olarak saklama.
4. Atıf taslağı her sonuç için Jooble, varsa source, değiştirilmemiş link. Kaynak eksikse say ve eksikliği gizleme. updated yayın tarihi değildir. snippet, maaş, type ve diğer alanları yayımlama. Tarih, seviye, beceri ve çalışma biçimi çıkarımı yapma. Kabul sırasında yalnız izinli operatör bellekte karşılaştırır.
5. Yol, gövde, anahtar ve ilan verisi tutulmadan her oturum sonunda geçici sonuçları bırak. İzinli toplu sayılar dışında veri saklama. İstek yetkisini kapat, operatör sürecini sonlandır, katalog ve kişisel tabloların değişmediğini kontrol et.

### Kabul ve durdurma kararı

- **Güvenlik** — Geçerli izin kaydı ve açık kullanıcı onayı, 0–3 istek, sıfır gizli veri çıktısı, sıfır kalıcı ilan içeriği, sıfır otomatik başvuru, sıfır kullanıcı bildirimi. Tek ihlal başarısızlıktır.
- **Teknik** — Tamamlanan tüm yanıtlar sözleşmeyi geçmeli. Kabul edilen satırların tamamında kimlik, başlık, şirket, izinli bağlantı ve Jooble atfı korunmalı. Sayfa içi tekrar sıfır. Sayfalar arası tekrarlar ayrı raporlanır. Boş yanıt geçerli olabilir, fakat gerçek satır sözleşmesini kanıtlamaz.
- **Uygunluk** — İlk karar eşiği en az iki sorguda toplam en az beş farklı, Türkiye’ye uygun başlangıç seviyesi teknoloji fırsatı. Kimlik başına bir kez say. Operatör yalnız izinli alanlardan hem konumu hem kıdemi doğrular. Belirsiz kayıtları ayrı say. Dönen, benzersiz, tekrar, konumsuz, kodlanan şehir, özgün kaynağı eksik, boş sayfa ve uygun sayısını raporla. Bu eşik öneridir, sağlayıcı garantisi veya gözlenmiş hacim değildir.
- **Sonuç** — Güvenli fakat düşük sinyal ek otomatik çağrı hakkı vermez. Başarı yalnız daha geniş, ayrıca onaylı bir ölçüme adaylık sağlar. İki haftalık hacim ölçümü, yayın, depolama, eşleştirme ve bildirim ayrı kararlardır.

## Kullanıcının yapması gerekenler

1. Önceden açığa çıkan anahtarı sağlayıcı tarafında iptal ettir ve iptal edildiğini teyit et. [Türkiye portalından](https://tr.jooble.org/api/about) CareerRadar kullanım amacı için farklı bir TR anahtarı iste. Anahtarı sohbete, Git’e, ekran görüntüsüne veya istemciye koyma.
2. Jooble’dan API sözleşmesinin güncel kopyasını ve kullanım kapsamını iste. Üç sorguluk özel deneme, izinli alanlar, kamusal gösterim, logo/metin ve link kuralları, kimlik/URL saklama, TTL ve kaldırma süresi, kişiselleştirme, otomatik izleme, bildirim ve ticari kullanım için ayrı yanıt al. İlk pilot yalnız kendi dar kapsamı açıkça onaylanırsa düşünülebilir. Diğer belirsiz haklar kapalı kalır.
3. Gizli olmayan izin referansını, TR kapsamını, başlangıç/bitiş veya yeniden inceleme gününü, kotayı ve eski anahtarın iptal teyidini paylaş. Yeni değeri sadece onaylı sunucu gizli bilgi mekanizmasına koy. Şimdilik çalışan sürece veya Compose’a enjekte etme. Yeni sürümün kaynağı doğrulanamıyorsa pilot yapılmaz.
4. Bütçe ve sızıntı korumaları tamamlandıktan sonra önerilen üç sorguya, tarihe ve üst sınıra ayrıca onay ver. Diğer kurumlara ileti, ortaklık başvurusu veya ücretli hizmet için ayrı yetki gerekir. Bu çalışmada kimseye mesaj gönderilmedi.
5. Gerçek kullanıcı ve kamuya yayın öncesi Türkiye’de iş aracılığı kapsamını, KVKK yükümlülüklerini, saklama ve silme takvimini, veri aktarımını ve sağlayıcı lisanslarını yetkin uzmanla değerlendir. Bu belge hukuki uygunluk kararı değildir.
