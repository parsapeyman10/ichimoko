package com.aurum.edge.core

import org.junit.Assert.*
import org.junit.Test

class ConditionEvidenceTextTest {
    @Test fun `reports actual cloud edges and order not a strict invented chain`() {
        val s = ConditionEvidenceText.order("5m", true, 47020.43, 47057.87, 46627.72, 46500.0, 46683.48, 100.0)
        assertTrue(s.contains("5m")); assertTrue(s.contains("کف 46500.0")); assertTrue(s.contains("سقف 46683.48"))
        assertTrue(s.contains("الزام قیمت نسبت به تنکان ندارد"))
        assertTrue(ConditionEvidenceText.cloud("15m", 105.0, 90.0, 100.0).contains("بالای ابر"))
        assertTrue(ConditionEvidenceText.cloud("5m", 95.0, 90.0, 100.0).contains("داخل ابر"))
    }
    @Test fun `ratio gives actual quotient and warns on unusable plan and obstacle`() {
        val result = ConditionEvidenceText.ratio(2.29, 773.61, 338.41, false, false)
        assertTrue(result.contains("2.29")); assertTrue(result.contains("ناکافی")); assertTrue(result.contains("غیرقابل استفاده"))
        assertTrue(ConditionEvidenceText.ratio(2.0, 10.0, 0.0, true, false).contains("نامعلوم"))
    }
}
