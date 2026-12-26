package com.kadir.namazim.onboarding

/** Ana ekrana eklenebilecek widget'lar: sahne, seri, geniş (G-219), sahne ve seri (G-230). */
enum class WidgetKind { SCENE, STREAK, WIDE, COMBINED }

/** Pil rehberinin hangi markanın adımlarını göstereceği (G-195, G-196). */
enum class BatteryBrand { SAMSUNG, XIAOMI, HUAWEI, OPPO, OTHER }

/**
 * İlk açılışta ve ayarlarda platformdan istenenler: alarm izni, pil ayarı, widget ekleme, sistem sayfaları,
 * e-posta, sürüm bilgileri. Pil optimizasyonu muafiyeti istenmez (G-103); yalnızca yol gösterilir.
 */
interface SystemSetup {
    /** Tam zamanlı alarm izni var mı (izin olmayan platformlarda hep `true`). */
    fun canScheduleExactAlarms(): Boolean

    /** Alarm izninin sistem sayfasını açar. */
    fun openExactAlarmSettings()

    /** Uygulama bildirim gösterebiliyor mu (izin verilmiş ve bildirimler kapatılmamış). */
    fun notificationsAllowed(): Boolean

    /**
     * Bildirim iznini ister (G-231: yalnızca "Bildirim çubuğunda vakit" açılınca). İzin zaten varsa ya da
     * platform izin istemiyorsa hemen `true`; kullanıcı reddederse `false`.
     */
    suspend fun requestNotificationPermission(): Boolean

    /** Uygulamanın bildirim ayarları sayfası (izin reddedildikten sonra açmak için). */
    fun openNotificationSettings()

    val batteryBrand: BatteryBrand

    /** Pil rehberinde "Telefonun: …" (kullanıcının telefona verdiği ad, yoksa marka + model). */
    val deviceName: String

    /** Pil ayarlarını açar (markaya göre en yakın sayfa; olmazsa uygulamanın bilgi sayfası). */
    fun openBatterySettings()

    /** Sistemin [kind] widget'ı için "ana ekrana ekle" penceresini açar (G-116); desteklenmiyorsa `false`. */
    fun requestPinWidget(kind: WidgetKind = WidgetKind.SCENE): Boolean

    /** Uygulama sürümü ("1.0.0"). */
    val appVersion: String

    /** İşletim sistemi sürümü ("14"). */
    val systemVersion: String

    /** Telefonun markası ve modeli (geri bildirim e-postası için; kullanıcının verdiği ad değil). */
    val model: String

    /** Telefonun e-posta uygulamasını hazır doldurulmuş açar (G-128); e-posta uygulaması yoksa `false`. */
    fun sendEmail(
        to: String,
        subject: String,
        body: String,
    ): Boolean

    /** Uygulamanın mağaza sayfası ("Play'de değerlendir"). */
    fun openStore()

    /** Sistemin yedekleme ayarları (bulunamazsa genel ayarlar). */
    fun openBackupSettings()

    /** Bağlantıyı tarayıcıda açar (uygulamanın kendisi internete bağlanmaz). */
    fun openUrl(url: String)
}
