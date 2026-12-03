package uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.mappers

import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.dto.CrimeMatchingDetailsResponse
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.model.enums.CrimeType
import uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.repository.projection.CrimeMatchingDetailsProjection
import java.time.ZoneOffset
import java.time.temporal.IsoFields

class CrimeMatchingDetailsMapper {
  fun toDto(projection: CrimeMatchingDetailsProjection): CrimeMatchingDetailsResponse = CrimeMatchingDetailsResponse(
    quarter = "QTR ${projection.createdAt.get(IsoFields.QUARTER_OF_YEAR)} - ${projection.createdAt.year}",
    batchIngestionDate = projection.createdAt.toInstant(ZoneOffset.UTC).toString(),
    policeForceArea = projection.policeForceArea.label,
    batchId = projection.batchId,
    crimeReference = projection.crimeReference,
    crimeType = CrimeType.from(projection.crimeTypeId).value,
    crimeDescription = projection.crimeText,
    emsId = projection.identifier,
    fullName = projection.name,
  )
}
