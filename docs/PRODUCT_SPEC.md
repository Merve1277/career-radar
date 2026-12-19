# Ürün tanımı

## Amaç ve hedef kitle

Adayın farklı sitelerde aynı ilanı tekrar incelemeden kendine uygun fırsatları bulmasını ve hangi başvurusunun hangi aşamada olduğunu hatırlamasını sağlamak.

| Kullanıcı | İhtiyaç | Başarı örneği |
|---|---|---|
| Üniversite öğrencisi | Şehir ve çalışma biçimine uygun staj | İzmir’de hibrit stajları bulur |
| Yeni mezun | İngilizce ve Türkçe başlıklar arasında giriş düzeyi pozisyonlar | Aynı pozisyonu tek sonuçta görür ve kaynağını doğrular |
| Junior teknoloji çalışanı | Becerilerine yakın roller ve başvuru takibi | Java eşleşmesinin nedenini görür, görüşmeyi kaydeder |

Bunlar kullanıcı görüşmeleriyle henüz doğrulanmamış varsayımlar. İlk kullanılabilirlik denemesinde her gruptan en az bir kişiyle toplam beş katılımcıya yönlendirmesiz görev ver. Hedef, en az dördünün üç dakika içinde uygun ilanı bulup kaydetmesi ve başvuru durumunu güncellemesi. Demo ilanı gerçek sanan olursa etiketleri yeniden değerlendir.

## MVP yolculukları

1. **Keşif.** Ziyaretçi hesap açmadan açık ilanları arar. Başlık veya şirket, şehir, seviye, çalışma biçimi ve beceriyle filtreler. Sonuç yoksa etkin filtreleri görüp temizler. Kaynak hatası boş sonuç gibi gösterilmez.
2. **Karar.** Detayda şirket, konum, bilinen koşullar, kaynaklar ve son doğrulama zamanı görünür. Eksik bilgi “Belirtilmemiş” olarak gösterilir. Uzaktan çalışma Türkiye’den başvuru hakkı anlamına gelmez. Canlı başvuru özgün kaynağın sitesinde yapılır.
3. **Takip.** Kullanıcı oturum açınca kaldığı ilana döner. İlanı kaydeder, dışarıda başvurduktan sonra durumunu elle değiştirir. Bağlantıya tıklamak durumu değiştirmez. Kapanan ilan takip listesinde işaretlenir. Takibi silmek dış başvuruyu etkilemez.
4. **Kişiselleştirme.** Üye isteğe bağlı tercihlerini girer, puanı ve nedenlerini görür. Bildirimleri açarsa yeni ve güçlü eşleşmeleri uygulama içinde okur. Tercihlerini silebilir ve bildirimleri kapatabilir.

5. **Kaynak rehberi ve manuel takip.** Ziyaretçi kurumları kategoriye göre bulur ve resmi bağlantıyı açar. Üye dış ilan bağlantısını, kısa başlığı, şirketi ve durumunu elle kaydedebilir. Kişisel kayıtlar yalnız sahibine görünür. İzinli canlı API sonuçları anonim ziyaretçiye kaynak atfıyla sunulur.

## Kapsam sınırları

Türkçe arayüz, özgün dilinde ilanlar, Türkiye konumlu veya Türkiye’den çalışmaya açık olduğu belirtilen fırsatlar. Kapsam dışı olduğu kesin ilanlar alınmaz. Coğrafi uygunluğu belirsiz uzaktan ilanlar inceleme bekler. İlk sürümde ilan başına tek konum ve tek güncel takip durumu desteklenir.

Demo ve canlı katalog ayrı çalışır. Demo modunda tüm ekranlarda “Demo verisi” bandı, her ilanda “Demo” etiketi bulunur. Gerçek başvuru bağlantısı ve dış bildirim yoktur.

CV yükleme, otomatik başvuru, işveren paneli, ücretli özellikler, yapay zekâ ile sıralama, e-posta bildirimleri ve mobil uygulama kapsam dışıdır.

## Açık kararlar

Öğrencilerin hangi filtreleri önce kullandığı, yeterli yerel ilan sunan izinli kaynaklar ve tercih edilen giriş sağlayıcısı doğrulanacak. İlk testlerde filtre kullanımını gözlemle, kaynak başına uygun ilan sayısını ölç. [Kaynak entegrasyon planı](SOURCE_INTEGRATION_PLAN.md) Jooble Türkiye ve Remotive önceliğini belirler. En az bir izinli canlı API hedeflenir. İkinci canlı kaynak doğrulanmadan çok kaynaklı canlı kapsam vaat etme.
