package com.eyeoftheworld.app.vision

object LabelUtils {
    private val cocoLabelsAr = listOf(
        "شخص", "دراجة", "سيارة", "دراجة نارية", "طائرة", "حافلة", "قطار", "شاحنة", "قارب",
        "إشارة مرور", "صنبور حريق", "علامة توقف", "عداد وقوف", "مقعد", "طائر", "قطة", "كلب",
        "حصان", "خروف", "بقرة", "فيل", "دب", "حمار وحشي", "زرافة", "حقيبة ظهر", "مظلة",
        "حقيبة يد", "ربطة عنق", "حقيبة سفر", "قرص طائر", "زلاجة", "لوح تزلج", "كرة رياضية",
        "طائرة ورقية", "مضرب بيسبول", "قفاز بيسبول", "لوح تزلج بعجلات", "لوح ركوب أمواج",
        "مضرب تنس", "زجاجة", "كأس نبيذ", "كوب", "شوكة", "سكين", "ملعقة", "وعاء", "موز",
        "تفاحة", "شطيرة", "برتقالة", "بروكلي", "جزر", "هوت دوج", "بيتزا", "دونات", "كعكة",
        "كرسي", "أريكة", "نبتة أصيص", "سرير", "طاولة طعام", "مرحاض", "تلفاز", "حاسوب محمول",
        "فأرة", "جهاز تحكم", "لوحة مفاتيح", "هاتف محمول", "ميكروويف", "فرن", "محمصة",
        "حوض", "ثلاجة", "كتاب", "ساعة", "مزهرية", "مقص", "دمية دب", "مجفف شعر", "فرشاة أسنان"
    )

    private val enToArDictionary = mapOf(
        "person" to "شخص",
        "human" to "إنسان",
        "face" to "وجه",
        "hand" to "يد",
        "fashion good" to "منتج أزياء",
        "clothing" to "ملابس",
        "shoe" to "حذاء",
        "footwear" to "أحذية",
        "glasses" to "نظارة",
        "sunglasses" to "نظارة شمسية",
        "hat" to "قبعة",
        "watch" to "ساعة يد",
        "bag" to "حقيبة",
        "backpack" to "حقيبة ظهر",
        "home good" to "غرض منزلي",
        "furniture" to "أثاث",
        "chair" to "كرسي",
        "table" to "طاولة",
        "desk" to "مكتب",
        "sofa" to "أريكة",
        "couch" to "أريكة",
        "bed" to "سرير",
        "lamp" to "مصباح",
        "light" to "إضاءة",
        "door" to "باب",
        "window" to "نافذة",
        "cup" to "كوب",
        "mug" to "قدح",
        "bottle" to "زجاجة",
        "glass" to "كأس زجاجي",
        "plate" to "طبق",
        "bowl" to "وعاء",
        "fork" to "شوكة",
        "spoon" to "ملعقة",
        "knife" to "سكين",
        "food" to "طعام",
        "fruit" to "فاكهة",
        "vegetable" to "خضار",
        "drink" to "مشروب",
        "coffee" to "قهوة",
        "tea" to "شاي",
        "bread" to "خبز",
        "apple" to "تفاحة",
        "banana" to "موزة",
        "orange" to "برتقالة",
        "pizza" to "بيتزا",
        "cake" to "كعكة",
        "plant" to "نبات",
        "flower" to "زهرة",
        "tree" to "شجرة",
        "leaf" to "ورقة شجر",
        "houseplant" to "نبتة منزلية",
        "electronic" to "جهاز إلكتروني",
        "electronics" to "إلكترونيات",
        "mobile phone" to "هاتف محمول",
        "phone" to "هاتف",
        "smartphone" to "هاتف ذكي",
        "laptop" to "حاسوب محمول",
        "computer" to "حاسوب",
        "monitor" to "شاشة",
        "screen" to "شاشة",
        "television" to "تلفاز",
        "keyboard" to "لوحة مفاتيح",
        "mouse" to "فأرة",
        "camera" to "كاميرا",
        "headphones" to "سماعات رأس",
        "speaker" to "مكبر صوت",
        "book" to "كتاب",
        "paper" to "ورقة",
        "notebook" to "دفتر",
        "pen" to "قلم",
        "pencil" to "قلم رصاص",
        "vehicle" to "مركبة",
        "car" to "سيارة",
        "truck" to "شاحنة",
        "bus" to "حافلة",
        "bicycle" to "دراجة",
        "motorcycle" to "دراجة نارية",
        "animal" to "حيوان",
        "cat" to "قطة",
        "dog" to "كلب",
        "bird" to "طائر",
        "sky" to "سماء",
        "building" to "مبنى",
        "room" to "غرفة",
        "wall" to "جدار",
        "floor" to "أرضية",
        "wood" to "خشب",
        "metal" to "معدن",
        "plastic" to "بلاستيك",
        "clock" to "ساعة",
        "toy" to "لعبة",
        "pillow" to "وسادة",
        "blanket" to "بطانية",
        "towel" to "منشفة",
        "box" to "صندوق",
        "place" to "مكان",
        "unknown" to "جسم غير مصنف"
    )

    fun getLabelAr(labelIndex: Int): String {
        return cocoLabelsAr.getOrElse(labelIndex) { "عنصر #$labelIndex" }
    }

    fun translateLabel(rawLabel: String): String {
        val normalized = rawLabel.trim().lowercase()
        if (normalized.isEmpty()) return "جسم مكتشف"
        enToArDictionary[normalized]?.let { return it }
        enToArDictionary.entries.firstOrNull { (k, _) ->
            normalized.contains(k)
        }?.let { return it.value }
        return rawLabel
    }

    fun categoryKey(rawLabel: String): String {
        val l = rawLabel.lowercase()
        return when {
            l.contains("person") || l.contains("human") || l.contains("face") -> "person"
            l.contains("electronic") || l.contains("phone") || l.contains("computer") || l.contains("laptop") || l.contains("screen") -> "tech"
            l.contains("food") || l.contains("fruit") || l.contains("drink") || l.contains("cup") || l.contains("bottle") -> "food"
            l.contains("fashion") || l.contains("clothing") || l.contains("shoe") || l.contains("bag") -> "fashion"
            l.contains("plant") || l.contains("flower") || l.contains("tree") || l.contains("animal") -> "nature"
            l.contains("car") || l.contains("vehicle") || l.contains("bike") -> "vehicle"
            else -> "general"
        }
    }
}
