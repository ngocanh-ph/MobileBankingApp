package com.mavbank.domain.banking

import com.mavbank.core.model.FaceEnrollmentStatus

object FaceEnrollmentTransition {
    fun allowed(from: FaceEnrollmentStatus, to: FaceEnrollmentStatus): Boolean = when (from) {
        FaceEnrollmentStatus.NOT_ENROLLED -> to == FaceEnrollmentStatus.PENDING
        FaceEnrollmentStatus.PENDING -> to == FaceEnrollmentStatus.ENROLLED
        FaceEnrollmentStatus.ENROLLED -> to == FaceEnrollmentStatus.RE_ENROLL_REQUIRED
        FaceEnrollmentStatus.RE_ENROLL_REQUIRED -> to == FaceEnrollmentStatus.PENDING
    }
}
