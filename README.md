# Zhilly Android

[Zhilly-PC](https://github.com/sacriphanius/Zhilly-PC/tree/14618c55a5d162bc8247e80acb0836f8a076d7e9) projesinin Android 8.0 ve üstü için bağımsız Türkçe uyarlaması. Bu depo artık telefon ve tablet uygulamasını içerir. Önceki donanım projesi Git geçmişinde korunur.

## İlk açılış

1. GitHub Actions içindeki **Zhilly Android** çalışmasından **Zhilly-Android** arşivini indir. İçindeki Zhilly.apk test anahtarıyla imzalanır. GitHub her temiz derlemede farklı bir test anahtarı üretebilir.
2. Bağlan düğmesine dokun ve konuşmak için mikrofon izni ver. Yazılı giriş mikrofon gerektirmez. İlk bağlantıda gösterilen kodu [XiaoZhi](https://xiaozhi.me/) konsolunda **Agents → Add Device** bölümüne gir. Uygulamaya geri dön.
3. Asistanın dilini ve sesini konsolda seç. Araç çağrıları için MCP desteğini aç. Uygulama ayrı bir OpenAI anahtarı istemez. İnternet ve çalışan bir XiaoZhi hesabı gerekir.

## Kontroller

Gözlere dokunarak konuşmayı başlat, dinlerken tekrar dokunarak sorunu bitir. Yanıt sırasında dokunarak araya gir. Bitir ile oturumu sonlandır. Sürekli konuşma açıksa asistan yanıttan sonra tekrar dinler. Yaklaşık 15 saniye sessizlik veya “görüşürüz” konuşmayı bitirir. Sessiz mod hoparlörü kapatır. Yanıt metni kaydırılabilir.

Yedi tema, gerçek ses düzeyiyle hareket eden çubuklar, yüz ifadeleri ve yerel not defteri bulunur. İsteğe bağlı “Zilli” uyandırması yalnızca ön planda, Android 12+ ve cihaz içi Türkçe tanıma hizmetiyle çalışır. Uygulamayı yeniden başlatınca kapalıdır. Tanıma hizmeti bulunmayan tabletlerde dokunarak başlat.

MCP araçları temayı, ifadeyi ve sessiz modu değiştirir. Pil ve kullanılabilir RAM bilgisini verebilir. Not ekleme ve okuma, uygulama açma, web arama, medya sesi ve zamanlayıcı için ekranda onay gerekir. Başka bir uygulamaya geçildiğinde ses oturumu kapanır. Linux masaüstü, kabuk, ekran otomasyonu, ağ tarama, mesh ve medya düzenleme araçları taşınmadı.

## Veriler

Uygulama, gerçek MAC yerine rastgele oluşturulmuş yerel bir kimlik kullanır. Zhilly-PC ile uyumlu sanal cihaz profiliyle HTTPS üzerinden api.tenclass.net adresinden eşleştirme ve bağlantı bilgilerini alır. Oturum belirteci bellekte tutulur. Ses ve yazı uzak XiaoZhi hizmetinde işlenir. Notlar yalnızca okuma isteği ekranda onaylanırsa gönderilir. Uygulama arka planda mikrofonu açık tutmaz. Kurulumu sıfırlamak sunucudaki cihaz kaydını silmez.

## Derleme

JDK 17, Android SDK 35 ve Gradle 8.10.2 ile depo kökünde çalıştırın.

```sh
git clone https://github.com/lostromb/concentus.git codec
git -C codec checkout 9edc8dcd3ae9f3fa4793c03ff3caeaec1add42c5
gradle testDebugUnitTest assembleDebug
```

İş akışı protokol ve 16/24 kHz Opus testlerini çalıştırır, APK imzasını doğrular, ardından Android 14 emülatöründe açılış, tema, yatay görünüm ve not ekranlarını kontrol eder. Canlı hesap ve mikrofon testi ayrıca yapılmalıdır.

## Katkılar

Zhilly-PC © sacriphanius, GPLv3. Bu Android uyarlaması GPLv3 kapsamında dağıtılır. XiaoZhi protokol davranışı Zhilly-PC'nin identity, ota_auth, ws_client ve MCP modüllerinden uyarlanmıştır. Kodlayıcı [Concentus](https://github.com/lostromb/concentus) (BSD), ağ istemcisi OkHttp (Apache 2.0). Lisanslar uygulamadaki Ayarlar menüsündedir.
