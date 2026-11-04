package com.mavbank.domain.banking

import com.mavbank.core.model.FaceEnrollmentStatus
import com.mavbank.core.model.UserId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BankingContractsTest {
    @Test fun officerSummaryContainsOnlyStatusMetadata() {
        val fields = BiometricEnrollmentSummary::class.java.declaredFields.map { it.name }.toSet()
        assertEquals(setOf("customerId", "status", "requestedAtMillis", "enrolledAtMillis"), fields)
        assertFalse(fields.any { it.contains("image", true) || it.contains("embedding", true) || it.contains("uri", true) })
        assertEquals(FaceEnrollmentStatus.PENDING, BiometricEnrollmentSummary(UserId("a"), FaceEnrollmentStatus.PENDING, null, null).status)
    }

    @Test fun faceEnrollmentFollowsRequiredTransitions() {
        val path = listOf(FaceEnrollmentStatus.NOT_ENROLLED, FaceEnrollmentStatus.PENDING,
            FaceEnrollmentStatus.ENROLLED, FaceEnrollmentStatus.RE_ENROLL_REQUIRED)
        path.zipWithNext().forEach { (from, to) -> assertEquals(true, FaceEnrollmentTransition.allowed(from, to)) }
        assertEquals(true, FaceEnrollmentTransition.allowed(FaceEnrollmentStatus.RE_ENROLL_REQUIRED, FaceEnrollmentStatus.PENDING))
        assertEquals(false, FaceEnrollmentTransition.allowed(FaceEnrollmentStatus.NOT_ENROLLED, FaceEnrollmentStatus.ENROLLED))
    }
}
