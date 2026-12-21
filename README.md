# Zhilly 2 · Android

[Zhilly-PC](https://github.com/sacriphanius/Zhilly-PC/tree/14618c55a5d162bc8247e80acb0836f8a076d7e9) tabanlı, Türkçe telefon ve tablet asistanı. Android 8.0 ve üzeri için hazırlanmıştır. GitHub Actions çıktısındaki test APK’sı `dev.dotch.zhilly.v2` paketiyle kurulur. V1 ve V2 yan yana çalışabilir. İlk sürümün notları ve eşleştirmesi otomatik aktarılmaz.

## Başlangıç

1. [Actions](https://github.com/dotch1r/zhilly2/actions/workflows/android.yml) sayfasında son başarılı çalışmadan **Zhilly-Android** arşivini indirip içindeki APK’yı kur. Derleme geçici test anahtarıyla imzalanır. Aynı paket kimliğinde farklı imzalı test sürümleri birbirinin üzerine kurulamaz.
2. **Bağlan** ile sesi aç veya bir mesaj gönder. Eşleştirme kodunu [XiaoZhi](https://xiaozhi.me/) konsolunda **Agents → Add Device** bölümüne gir, ardından geri dön. Konsoldan Türkçe ses ve araç çağrıları için MCP’yi seç. XiaoZhi hizmeti ve internet gerekir.
3. Gözlere dokunarak konuş, dinlerken dokunarak soruyu gönder veya konuşma sırasında araya gir. **Bitir** sohbeti kapatır. **Sessiz** hoparlörü kapatır. **Ayarlar → Sürekli sohbet** ile yanıttan sonra yeniden dinlemeyi değiştir.

## Ses ve yüzen ada

**Ayarlar → Sesle uyandır → Kelime öğret** yoluyla üç örnek ver. Her istemde yalnızca “Zhilly” de, yarım saniye bekle. Aynı telaffuzu kullan. İstersen başka bir kısa ismi kaydet. Eğitimden sonra ön planda dinleme açılır. Sesli yanıtta uyandırma kelimesini tekrarlayarak veya gözlere dokunarak araya girebilirsin. Test için normal konuşma mesafesinden birkaç kez dene. Yanlış tetiklenirse hassasiyeti düşür veya sessiz bir yerde yeniden öğret.

Uyandırma, cihazda eğitilen ses özelliklerini zaman ekseninde karşılaştırır. Kimlik doğrulama amacıyla kullanılmaz. Ses kaydı yerine üç örneğin sayısal özellikleri cihazda saklanır. **Ses örneklerini sil** ile temizlenebilir. Mikrofon gürültü azaltma ve yankı engelleme cihaz desteğine bağlıdır.

**Ada** menüsünden çift dokunmalı ada, ada ile uyandırma veya yalnız arka planda uyandırmayı seç. Mikrofon, bildirim ve gerekiyorsa diğer uygulamaların üzerinde gösterme izinlerini verip ana ekrana dön. Ada sürüklenebilir. Tek dokunma genişletir, çift dokunma konuşmayı başlatır, uzun basma uygulamaya döner. Çarpı önce sohbeti, boşta ise servisi kapatır. Bildirimdeki **Durdur** ile arka plan servisini kapatabilirsin. Ön planda uyandırma ayrıca kapatılabilir. Kilitliyken yeni ses oturumu başlamaz. Sürekli dinleme pil tüketir ve üreticinin güç yönetimi servisi durdurabilir.

## Asistan ve telefon

- **Gör** kamera veya seçilen görüntüyü yerel ML Kit etiketleme ve Latin harfli metin tanımayla inceler. **Ekranı bir kez oku**, Android’in paylaşım izninden beş saniye sonra tek kare alır. Sonucu incelemek için Zhilly’ye dön. Korumalı ekranlar ve bazı uygulamalar görüntü vermeyebilir.
- **PDF veya metin belgesi** seçilen PDF’nin ilk 12 sayfasını OCR ile veya düz metni UTF-8 olarak okur. Önizleme en fazla 10.000 karakterdir. Uzun yanıtlar sunucu limitlerine bağlıdır. Düzenlediğin metin yalnızca **Özetle** veya **Açıkla** dediğinde gönderilir. Görüntü ve PDF dosyası doğrudan gönderilmez.
- **Çevir** sekiz hedef dille çalışır. Mesaj kutusu boşsa konuş, doluysa yazdığını çevir. Sesli mod cümleler halinde çevirir. **Bitir** ile çık.
- **Hafıza ve karakter** içindeki tarz bilgisi soruya eklenir. Hatırlanacak notları eklemek isteğe bağlıdır. Paylaşımı açtığında kişisel hafıza da normal sorularla birlikte gönderilir. İki alanı boşaltıp kaydederek silebilirsin. Sesli kişiselleştirme veya çeviri ek sunucu isteği nedeniyle gecikme yaratabilir.
- **Telefon** fener, ekran parlaklığı, medya, alarm, SMS taslağı ve uygulama seçimini içerir. Sesli işlemler için XiaoZhi’nin MCP araçlarını çağırması gerekir. Kontrol istekleri ekranda onaylanır. Mesajın alıcısını ve gönderimini kullanıcı belirler. Otomatik parlaklık, elle değer seçildiğinde kapanır.
- **Ayarlar → Göz teması** 15 görünüme sahiptir. Gözlere uzun basarak tam ekran masaüstü moduna girip çıkabilirsin.

## Gizlilik ve kapsam

Gerçek MAC yerine rastgele sanal bir kimlik kullanılır. HTTPS üzerinden api.tenclass.net adresinden eşleştirme ve bağlantı bilgileri alınır. Uyanma sonrasında veya elle başlatılan sesli oturumda konuşma XiaoZhi’ye gider. Sohbet geçmişi diske yazılmaz. Birikmiş notlar, profil, uyandırma örnekleri ve ayarlar uygulamanın özel alanındadır. Linux kabuğu, ağ tarama, masaüstü otomasyonu ve harici kart entegrasyonu bulunmaz.

## Derleme

JDK 17, Android SDK 35 ve Gradle 8.10.2 ile depo kökünde çalıştırın.

```sh
git clone https://github.com/lostromb/concentus.git codec
git -C codec checkout 9edc8dcd3ae9f3fa4793c03ff3caeaec1add42c5
gradle testDebugUnitTest assembleDebug
```

İş akışı protokol, sentetik ses şablonu ve 16/24 kHz Opus testlerini çalıştırır, APK imzasını doğrular, ardından Android 14 emülatöründe açılış, menüler, tema değişimi, yatay görünüm, masaüstü modu, notlar ve yüzen servisi kontrol eder. Canlı hesap ve mikrofon testi ayrıca yapılmalıdır.

## Katkılar

Zhilly-PC © sacriphanius, GPLv3. Bu Android uyarlaması GPLv3 kapsamında dağıtılır. XiaoZhi protokol davranışı Zhilly-PC'nin identity, ota_auth, ws_client ve MCP modüllerinden uyarlanmıştır. Kodlayıcı [Concentus](https://github.com/lostromb/concentus) (BSD), ağ istemcisi OkHttp (Apache 2.0). Google ML Kit (metin tanıma ve görüntü etiketleme) için [kullanım koşulları](https://developers.google.com/ml-kit/terms) geçerlidir. Lisanslar uygulamadaki Ayarlar menüsündedir.
