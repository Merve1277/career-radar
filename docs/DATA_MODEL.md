# PostgreSQL veri modeli

> **M5.1** — V13 ile ingestion_source_state.last_request_at ve ingestion_runs keşif, güncelleme ve durum sayaçları eklendi. monitoring_preferences hesap başına başlangıç ve tercih tutar. opportunity_notifications hesap ve ilan çifti benzersizdir, is_demo=false bileşik dış anahtarı demo kaynaklı bildirimleri engeller. İlan kapanışı okuma zamanını ve geçmişi değiştirmez.

> **M5.0.2** — V12 geçişi JOBICY kaynağını zamanlamaya kapalı ekler. listings üzerinde availability, verified_at, eligibility, region, source_levels ve source_types tutulur. Aynı kaynak ve dış kimlikte mevcut job_id korunur. Yalnız ACTIVE ve süresi geçmemiş ilanlar gösterilir. UNKNOWN kapanış sayılmaz. applications için bileşik yabancı anahtar job_id ile demo değerini eşleştirir. Kapanış kişisel geçmişi silmez.

M1 V1 temeli, M2.1 V2/V3 katalog şeması ve M2.2 V4 Jooble istek durumu ve M2.3 V5 lease/çalışma geçmişi ile M3.2 V6 istihdam türü ve M3.3 V7 isteğe bağlı ilan metinleri uygulanmıştır. M4.1 V8 accounts tablosunu ekler. M4.2 V9 career_profiles ve M4.3 V10 saved_jobs tablolarını ekler. V11 kişisel takip tablolarını ekler. Bildirim tabloları taslaktır. Birincil anahtar id UUID, zamanlar UTC anlarını taşıyan timestamptz, API alanları camelCase, SQL sütunları snake_case olacak. Tüm ilişki sütunları yabancı anahtardır. Temel kayıtlarda created_at ve updated_at bulunur.

## Hesap ve takip

| Tablo | Alanlar ve kısıtlar |
|---|---|
| accounts | id UUID, issuer VARCHAR(512) ve subject VARCHAR(255) birlikte benzersiz ve zorunlu, created_at TIMESTAMPTZ. E-posta, ad, parola ve sağlayıcı belirteçleri tutulmaz |
| applications | Hesap sahibine bağlı kişisel fırsat, isteğe bağlı katalog bağlantısı, durum ve sürüm |
| application_history | Takip kimliği ve sürümüyle benzersiz zaman damgalı durum |
| saved_jobs | account_id ve job_id birleşik birincil anahtardır. İki UUID sırasıyla accounts.id ve jobs.id alanlarına ON DELETE CASCADE ile bağlıdır. saved_at TIMESTAMPTZ ilk kayıt anıdır. |
| career_profiles | account_id UUID birincil anahtar ve accounts.id dış anahtarıdır (ON DELETE CASCADE). profile JSONB zorunlu nesne, updated_at timestamptz son kayıt zamanıdır. |
| notifications | account_id, job_id birlikte benzersiz. score 0–100, read_at boşsa okunmamış |

V8 doğrulanmış OIDC kimliğini (issuer, subject) üzerinden tek bir atomik INSERT ON CONFLICT ile eşler. İki sağlayıcıdaki aynı subject farklı hesaplara aittir. Oturum bilgisi veritabanında tutulmaz. Yerel sağlayıcı ile üretim aynı veritabanını paylaşmamalıdır.

İleri aşama taslağında hesap 0 veya 1 profile, çok sayıda takip ve bildirime sahiptir. Hesap silinince career_profiles, saved_jobs, applications ve ileride notifications tablolarında CASCADE uygulanır. Profil silinince tarama durur, takipler ve geçmiş bildirimler kalır. Okunmuş bildirimi tekrar üretme.

Takip durumları PLANNED, APPLIED, INTERVIEW, OFFER, REJECTED, WITHDRAWN. Kullanıcı hatasını düzeltebilmesi için durumlar arasında serbest geçiş vardır. İlk kayıt herhangi bir geçerli durumla açılabilir.

## Katalog ve kaynak geçmişi

| Tablo | Alanlar ve kısıtlar |
|---|---|
| sources | code benzersiz, name, kind, official_url, status, is_demo, enabled, permission_ref, researched_at, review_at, interval_minutes, next_run_at (eski plan alanı), scheduled_enabled, last_success_at |
| ingestion_runs | source_id, started_at, finished_at, status, fetched_count, accepted_count, rejected_count, attempt_count, retry_count, duration_ms, error_code. Durum RUNNING, SUCCESS, PARTIAL veya FAILED |
| ingestion_source_state | source_id PK/FK, lease_token (runId), lease_until, next_run_at, blocked_until, access_denied, utc_date, attempt_count |
| jobs | is_demo, dedup_key isteğe bağlı, first_published_at, closed_at isteğe bağlı. Dolu anahtarlar için (is_demo, dedup_key) benzersiz |
| listings | source_id, external_id birlikte benzersiz. job_id, is_demo, last_seen_run_id, last_seen_at, missing_count, active, title, company, normalized_title, normalized_company, city_code, level, work_mode, employment_type, skills text[], description, requirements, apply_url, posted_at, expires_at |

Bir kaynak çok sayıda tarama ve ilan kaydı üretir. Bir jobs satırı birden çok listings satırını birleştirir. title ve company zorunlu. Bilinmeyen konum, seviye, çalışma biçimi ve tarihler null olur. Canlı kayıtta geçerli apply_url zorunlu. Demo için null. Kaynak ile ilan ortamı ve taramanın kaynak sahipliği birleşik yabancı anahtarlarla veritabanında doğrulanır. sources durum CHECK kısıtı ve izin_ref kuralıyla yetkisiz kaynak açılmasını engeller. V3, 33 kapalı gerçek araştırma kaynağı ve iki dahili VERIFIED/SYNTHETIC kaynak sağlar. researched_at araştırma tarihi, review_at ilerideki izin inceleme tarihidir. RUNNING için kaynak başına kısmi benzersiz indeks vardır. V5 lease alanlarını ingestion_source_state tablosuna ekler; kaynak başına tek satır ve runId/sourceId birleşik FK ile sahiplik ilişkilendirilir. next_run_at için bu tablo otoritatiftir. scheduled_enabled yalnız doğrulanmış dahili sentetik kaynaklara izin verir. Lease ve token birlikte dolu veya null olur. Run duration_ms tamamlanmış çalışmalarda zorunludur. Processed = accepted_count + rejected_count. Önceki RUNNING kayıtları V5 geçişinde INTERRUPTED olarak sonlandırılır. Job first_published_at katalogda ilk görünme anıdır; sağlayıcının posted_at alanı ayrı saklanır.

Gösterim ve filtreleme aynı aktif kaynak satırına dayanır. İlanı ve kaynak satırlarını aynı işlemde güncelle. Son aktif kayıt kaybolduğunda closed_at yaz. Saklama izni biten içeriği ve ilgili anahtarı temizle. Takip varsa yalnızca ilan kimliği ve kapalı durumu kalabilir. Takip veya bildirim varken jobs silinmez. Kaynakları kapatarak devreden çıkar.

Manuel kayıtlarda job_id boş kalır, sahiplik account_id ile doğrulanır. Takip durumları ortak enum kullanır. Jooble için V4 jooble_request_state tablosu kaynak başına tek satır tutar. source_id birincil/yabancı anahtar, utc_date aktif UTC günü, request_count 0–80, blocked_until ve access_denied alanlarıdır. Atomik upsert günlük bütçeyi aşamaz. UTC günü ilerlediğinde sayaç sıfırlanır, engel süresi ve erişim reddi korunur. Jooble sonuçları ve API anahtarı bu tabloda veya katalogda saklanmaz. İzinli cache ve takip referansı saklama kuralları sağlayıcı koşullarıyla kesinleşir. Manuel kayıt bağlantısı kullanıcı girdisidir ve sunucu bu URL'yi çağırmaz.

## M3.2 ilan görünürlüğü ve veri geçişi

V6 ile listings.employment_type alanı eklendi. CHECK kısıtı FULL_TIME, PART_TIME ve INTERNSHIP değerlerini kabul eder. Bilinmeyen değer null kalır. Deneyim seviyesi, istihdam türü ve çalışma biçimi bağımsız alanlardır. Sentetik roller bu üç alanı birlikte tanımlar. V6 yalnız bilinen demo kaynak, şirket, başlık ve dış kimlik kalıplarına uyan kayıtları yerinde günceller. İlan UUID’leri, dış kimlikler, şirketler ve tekilleştirme anahtarları korunur.

Pano ve arama aynı görünürlük sorgusunu kullanır. İzinli ve aktif, süresi dolmamış satırlar arasından son görülme zamanı ve ardından kayıt UUID’si azalan sırada ilk satır seçilir. Arama, toplam ve sayfalama bu seçimden sonra uygulanır. M3.4 ile toplam, sayfalamadan önce COUNT(*) OVER () kullanılarak aynı sorguda hesaplanır. Yalnız ilk sayfadan sonraki boş sayfalarda toplam için ikinci sorgu gerekir. İki okuma da aynı salt okunur REPEATABLE READ işlemi içindedir. [Sorgu planı ve ölçümler](M3_QA.md) mevcut indeksleri koruma kararını açıklar.

## M3.3 ilan içeriği

V7 listings tablosuna NULL kabul eden description ve requirements metin alanlarını ekler. Önceki kayıtlar ve kimlikler korunur. Bu alanlar mevcut sentetik veri kümesinde yoktur. Detay en güncel izinli kaydın metinlerini okur. Birleştirilmiş ilanda diğer etkin ve izinli kaynaklar yalnızca atıf listesine eklenir. expires_at görünürlük sınırıdır, son başvuru tarihi olarak sunulmaz.

## Değerler ve sorgular

- level için INTERN, NEW_GRAD, JUNIOR. work_mode için REMOTE, HYBRID, ONSITE. city_code iki haneli Türkiye il kodu, örneğin 35. Kapalı değer kümelerini CHECK ile doğrula.
- Beceriler tekrarsız, normalize edilmiş en fazla 30 etikettir. Küçük bir eş anlamlılar sözlüğü kullan. Java ve JavaScript ayrı kalır.
- Açık jobs için (first_published_at DESC, id DESC), listings için (job_id, active), kaynaklar için (enabled, next_run_at), takipler için (account_id, updated_at DESC), bildirimler için (account_id, created_at DESC) indeksleriyle başla.
- İlk arama normalize başlık ve şirket üzerinde parametreli alt dize sorgusudur. Gerçek sorgu planını ölçmeden ek indeks veya arama servisi ekleme.
- Tarama günlükleri için öneri 30 gün. Son görülen tarama silinirse last_seen_run_id null olur, last_seen_at korunur. Yedekten dönüş için gereken silme kaydının asgari içeriği ve erişim süresi canlı öncesinde kararlaştırılacak.

## M4.2 profil kayıtları

Hesap başına en fazla bir satır vardır. İlk PUT işleminde oluşur. Parametreli INSERT ON CONFLICT ile tüm profil tek transaction içinde yazılır. Eşzamanlı düzenlemede son başarılı yazma geçerlidir. V9 metin uzunlukları, sınıflandırmalar ve dizi boyutları için CHECK kuralları içerir. Öğelerin türü, il kodu, tekilleştirme ve izin verilen alanlar uygulamada doğrulanır. Kimlik bilgileri ve OIDC belirteçleri profil verisine eklenmez.

## M4.3 kişisel ilan kaydı

İlan içeriği kopyalanmaz. V10 yalnız hesap ve katalog ilanı arasındaki bağı ve kayıt zamanını saklar. Hesap ve kayıt tarihi ile ilan kimliği üzerindeki birleşik indeks iki yönde kararlı sıralamayı, job_id indeksi ilan silinince ilişkilerin bulunmasını destekler. INSERT ON CONFLICT DO NOTHING yinelenen isteklerde ilk tarihi korur. Kaldırıp yeniden ekleme yeni tarih oluşturur.

Kapanma ve kaynak izninin değişmesi fiziksel silme değildir. Katalog görünürlük sorgusu liste ve durum yanıtlarına da uygulanır. Aynı ilan tekrar erişilebilir olduğunda önceki kayıt görünür. Hesabın silinmesi katalog ilanını silmez. Başvuru takibi ayrı kapsamdır.

## M4.4 kayıt yaşam döngüsü

V11 applications.account_id alanını accounts.id ile ilişkilendirir. Hesap silinince takipler, takip silinince geçmiş CASCADE ile silinir. Katalog işinin kapanması veya kayıtlardan kaldırılması takibi etkilemez. Fiziksel olarak silinen ilan bağlantısı SET NULL olur. Kaynak demo niteliği korunur. Aynı hesapta aynı katalog job_id veya manuel kayıtta birebir aynı dolu official_url ikinci defa eklenemez.

Her güncellemede sahiplik, kimlik ve version aynı SQL koşulunda denetlenir. İlk sürüm 0'dır. Başarılı düzenleme sürümü bir artırır. İlk durum ve gerçek durum değişiklikleri aynı transaction içinde PostgreSQL tetikleyicisi ile application_history tablosuna yazılır. Not düzenlemesi veya aynı durum tekrarı geçmişi çoğaltmaz. changed_at bir UTC anıdır. deadline, applied_on ve interview_on saat içermeyen kullanıcı tarihleridir. Geçmişte özel notların kopyası tutulmaz.

### V14 — Jobicy sayfalama durumu

ingestion_source_state üzerinde jobicy_cursor (1–4096 karakter) ve jobicy_cursor_until (timestamptz) birlikte boş veya doludur. [İşlem ve süre kuralları](JOBICY_MONITORING.md) geçerlidir. [Kamu kadro modeli](TURKIYE_SOURCE_STRATEGY.md) taslak aşamasındadır.

V15 jobicy_head_at ile ek tur sırasında ilk sayfanın normal kontrol zamanını korur.

## V16 — Kişisel alım koşulları ve hatırlatmalar

applications tablosunda [API alanlarına](API_DESIGN.md) karşılık gelen isteğe bağlı alım koşulları bulunur. Başvuru geçmişi ve iyimser sürüm denetimi değişmedi. Planlama tetikleyicisi aynı işlemde application_reminders satırlarını günceller. Hesap ve kayıt ikilisi bileşik yabancı anahtardır. Kayıt silinirse hatırlatmalar da silinir. Kayıt, olay türü, gün ve hatırlatma farkı benzersizdir. Tarihi aynı kalan olay için okundu bilgisi korunur.

Görünürlük anı ilgili günün Europe/Istanbul gece yarısıdır. O gün sonradan kurulan hatırlatma kaydedildiğinde görünür. Geçmiş günlere bildirim üretilmez. Gelecek bildirimler due_at değerine kadar sayılmaz. Son başvuru yalnız PLANNED, sınav ve görüşme PLANNED, APPLIED ve INTERVIEW için geçerlidir. Tarih veya tercih kaldırıldığında, tarih değiştiğinde ya da takip sona erdiğinde ilgili eski bildirimler de kaldırılır. Bunlar kalıcı denetim geçmişi değildir. Ayrı bir canlı kaynak zamanlayıcısı gerekmez.

## V17 — Özel profil ve bildirim tercihi

career_profiles.profile alanına [isteğe bağlı ek alanlar](API_DESIGN.md) ve sınırlar eklendi. Eski profiller okunurken eksik alanlar boş döner. monitoring_preferences.relevant_only varsayılan false değerini alır. Yeni ilan olayı eşitleme işlemi içinde işlenir. Eşleştirme için ek kişisel veri kopyası veya puan tablosu tutulmaz. opportunity_notifications benzersizliği ve application_reminders bağımsızlığı korunur.
