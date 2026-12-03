package uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.repository.projection

import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.model.enums.PoliceForce
import java.time.LocalDateTime

interface CrimeMatchingDetailsProjection {
  val createdAt: LocalDateTime
  val policeForceArea: PoliceForce
  val batchId: String
  val crimeReference: String
  val crimeTypeId: String
  val crimeText: String
  val identifier: String
  val name: String
}
