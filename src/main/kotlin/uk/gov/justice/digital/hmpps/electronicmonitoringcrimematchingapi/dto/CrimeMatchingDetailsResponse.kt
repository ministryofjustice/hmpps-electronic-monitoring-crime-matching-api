package uk.gov.justice.digital.hmpps.electronicmonitoringcrimematchingapi.dto

class CrimeMatchingDetailsResponse(
  val quarter: String,
  val batchIngestionDate: String,
  val policeForceArea: String,
  val batchId: String,
  val crimeReference: String,
  val crimeType: String,
  val crimeDescription: String,
  val emsId: String,
  val fullName: String,
)
