package com.diolog.tracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VehicleProfileAnalyzerTest {

    @Test
    fun `analyzes Honda Dio city traffic vs highway and older bike`() {
        val cityNew = VehicleProfileAnalyzer.analyze(
            modelName = "Honda Dio 110",
            modelYear = 2025,
            engineCc = 110,
            condition = RidingCondition.CITY,
            currentYear = 2026
        )
        assertEquals(3500, cityNew.serviceIntervalKm)
        assertEquals(90, cityNew.serviceIntervalDays)
        assertEquals(365, cityNew.pucValidityDays)
        assertEquals(44.0, cityNew.expectedMileageKmPerL, 0.01)

        val highwayOld = VehicleProfileAnalyzer.analyze(
            modelName = "Honda Dio 110",
            modelYear = 2019,
            engineCc = 110,
            condition = RidingCondition.HIGHWAY,
            currentYear = 2026
        )
        assertEquals(4000, highwayOld.serviceIntervalKm)
        assertEquals(90, highwayOld.serviceIntervalDays)
        assertEquals(180, highwayOld.pucValidityDays)
        assertTrue(highwayOld.summaryReason.contains("7yr age adjusted"))
    }
}
