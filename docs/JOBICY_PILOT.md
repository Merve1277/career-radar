# Jobicy yerel pilotu · 22 Aralık 2026

**Tamamlandı.** Dört istek hakkı tükendi. Yeni çağrı, zamanlama, yayın ve bildirim izni yok. Jooble kapalı. [API ve kullanım koşulları](https://jobicy.com/jobs-rss-feed) ile [kaynak araştırması](ALTERNATIVE_JOB_SOURCES.md) esas alındı. Ücretsiz gösterimde kaynak Jobicy olarak görünür kalmalı ve orijinal Jobicy bağlantısı kullanılmalı.

## İstek günlüğü

UTC başlangıç saatleri. Anahtarsız GET, HTTP 200, yönlendirme ve tekrar yok. Sunucu adresi https://jobicy.com ve aşağıdaki yollar kullanıldı. İkinci durum kontrolü yerine giriş düzeyi araması seçildi.

| Saat | Yol | Sonuç |
|---|---|---|
| 14:33:17 | `/api/jobs?get=locations` | Türkiye için turkiye ve küresel anywhere doğrulandı |
| 14:34:19 | `/api/jobs?count=10&geo=turkiye&industry=engineering,data-science,cybersecurity` | 10 ilan |
| 14:35:20 | `/api/jobs?count=10&geo=turkiye&level=entry-level,junior&industry=engineering,data-science,cybersecurity` | 1 tekrar |
| 14:36:21 | `/api/jobs/status?ids=156186,150994,146757,151013,170273,170195,170135,170129,163118,155746` | 10 active, 0 closed, 0 unknown |

11 satır, 10 benzersiz kaynak kimliği, 0 geçersiz. Yalıtılmış inceleme deposunda 10 kayıt, uygunluk filtresinde 4 aday. Uygunluk bir çalışma izni garantisi değildir. Kaynakta aktif bilgisi kontrol anına aittir. Açıklamadan konum çıkarımı sezgiseldir.

| Jobicy bağlantısı | Karar |
|---|---|
| [EverAI · LLM Engineer](https://jobicy.com/jobs/170273-llm-engineer-post-training-remote-turkey) | Türkiye açıkça yazılı. Kaynak düzeyi director. |
| [Canonical · Distributed Systems Testing Software Engineer](https://jobicy.com/jobs/151013-distributed-systems-testing-software-engineer-python-go) | Anywhere, kıdem belirtilmemiş. |
| [FirstPrinciples · Senior Engineering Manager](https://jobicy.com/jobs/170195-senior-engineering-manager-4) | Anywhere, senior. |
| [Welo Global · Finnish Tech Linguistic Tester](https://jobicy.com/jobs/146757-finnish-tech-linguistic-tester) | Anywhere, hem junior hem entry-level etiketli tek ilan. Fince odaklı. |
| [Canonical · Secure Container Images](https://jobicy.com/jobs/150994-software-engineer-secure-container-images) | Anywhere ile açıklamadaki EMEA çelişkisi nedeniyle dışlandı. |
| [Spotify](https://jobicy.com/jobs/156186-senior-web-engineer-subscriptions), [Testlio](https://jobicy.com/jobs/170135-principal-software-architect-3), [RevenueCat](https://jobicy.com/jobs/170129-director-of-data-science-2), [Consensys](https://jobicy.com/jobs/163118-senior-manager-application-security), [EDB](https://jobicy.com/jobs/155746-machine-learning-engineer-governance-ml-platform) | EMEA etiketi veya bölge listesi Türkiye uygunluğunu tek başına doğrulamıyor. |

Üç Türkiye teyitli fırsat eşiği karşılanmadı. Yeni mezun etiketi çıkarılmadı. Tüm sonuçlar tam zamanlı. Örneklem genel pazar hacmini göstermez.

## Teknik sınırlar

Canlı yanıtlar tekrar denemesiz curl ile özel geçici dizine alındı. Dört yanıt aynı URI'lerde Spring RestClient ve MockRestServiceServer ile ağsız işlendi. JVM üzerinden canlı taşıma doğrulanmadı. JobicyReplay yalnız yerel yanıt dosyalarını ve eşleşen URL kayıtlarını okur. Test verileri sentetiktir. Gerçek içerik Git'e, uygulama veritabanına veya günlüklerine yazılmaz. Doğrulama sonrası geçici ilan içeriği silinir.

JobSearchAdapter ve JobNormalizer kullanılır. Spring bean kaydı, zamanlayıcı ve genel API bağlantısı yoktur. Şehir boş, çalışma biçimi uzaktan. Katalogda bulunmayan düzey ve sözleşme türleri kaynak etiketleri olarak korunur. Açıklama düz metne çevrilir. Tek yazarlı yerel JSON deposunda Jobicy kimliğiyle güncelleme yapılır. Akıştan kaybolma durum değişikliği oluşturmaz. Yalnız active kayıtlar değerlendirilir. Eksik durum unknown olur. Gerçek kapanış gözlenmedi, kapalı ve bilinmeyen geçişler yerel testte doğrulanır.

Bütçe adaptör örneğine özeldir. 429 oturumu durdurur, Retry-After bildirilir, yeniden deneme yapılmaz. Çoklu süreç veya yeniden başlatma için kalıcı kota ve güncellik denetimi olmadan zamanlanmış kullanıma açılmamalıdır.
