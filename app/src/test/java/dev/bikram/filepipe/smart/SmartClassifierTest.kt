package dev.bikram.filepipe.smart

import org.junit.Assert.assertEquals
import org.junit.Test

class SmartClassifierTest {
    private val config = """
        [الأشخاص]
        Me: احمد سالم
        Family: خالد سالم، منى سالم، يوسف سالم
        People: كريم عادل، اصدقاء الدفعة

        [انواع المستندات]
        توكيل، رخصة، بطاقة، تفويض، تقرير، عقد، شهادة، ايصال

        [المواضيع]
        Education/Cairo university/Programming: برمجة، programming
        Education/Cairo university/Databases: قواعد البيانات، database
        Education/Cairo university/Networks: شبكات، network
        Education/Courses/Power BI: power bi، باور بي اي
        Education/Courses/Android: android، اندرويد
        Work/الهيئة العمرانية: الهيئة العمرانية، جهاز المدينة
        Private/Passwords: كلمة المرور، باسورد، password
    """.trimIndent()

    private val c = SmartClassifier(config)

    private fun move(name: String) = (c.classify(name) as Decision.Move).folder

    @Test fun documentOfPerson() {
        assertEquals("Documents/Me", move("توكيل سيارة احمد سالم.jpg"))
        assertEquals("Documents/Family", move("تقرير طبي خالد سالم.pdf"))
        assertEquals("Documents/People", move("تفويض كريم عادل.pdf"))
    }

    @Test fun momentOfPerson() {
        assertEquals("Moments/Me", move("أحمد سالم رحلة.jpg"))
        assertEquals("Moments/People", move("أصدقاء الدفعة.jpg"))
    }

    @Test fun topics() {
        assertEquals("Education/Cairo university/Programming", move("محاضرة برمجة 1.pdf"))
        assertEquals("Education/Courses/Power BI", move("Power BI project sales.pdf"))
        assertEquals("Work/الهيئة العمرانية", move("خطاب الهيئة العمرانية 2026-11-20.pdf"))
        assertEquals("Private/Passwords", move("password screenshot test.png"))
    }

    @Test fun arabicSpellingVariants() {
        assertEquals("Documents/Me", move("توكيل سياره أحمد سالم.jpg"))
    }

    @Test fun unknownStaysInPlace() {
        assertEquals(Decision.Keep, c.classify("IMG_20261206_101500.jpg"))
        assertEquals(Decision.Keep, c.classify("وصفة طعام.txt"))
    }

    @Test fun ambiguousGoesToReview() {
        assert(c.classify("برمجة تطبيقات android.pdf") is Decision.Review)
        assert(c.classify("صورة خالد سالم وكريم عادل.jpg") is Decision.Review)
    }
}
