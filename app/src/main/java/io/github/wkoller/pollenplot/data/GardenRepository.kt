package io.github.wkoller.pollenplot.data

import io.github.wkoller.pollenplot.domain.garden.PlantStatus
import io.github.wkoller.pollenplot.data.db.remember
import io.github.wkoller.pollenplot.domain.garden.StructureKind
import io.github.wkoller.pollenplot.domain.garden.Structure
import io.github.wkoller.pollenplot.data.db.PlantZoneEntity
import io.github.wkoller.pollenplot.data.db.PlantEntity
import io.github.wkoller.pollenplot.data.db.SightingPlantEntity
import kotlinx.coroutines.flow.combine
import androidx.room.withTransaction
import io.github.wkoller.pollenplot.data.db.CandidateEntity
import io.github.wkoller.pollenplot.data.db.CareDraftEntity
import io.github.wkoller.pollenplot.data.db.DetectionEntity
import io.github.wkoller.pollenplot.data.db.EmbeddingEntity
import io.github.wkoller.pollenplot.data.db.FloweringEntity
import io.github.wkoller.pollenplot.data.db.PhotoEntity
import io.github.wkoller.pollenplot.data.db.PollenplotDatabase
import io.github.wkoller.pollenplot.data.db.ScannedMediaEntity
import io.github.wkoller.pollenplot.data.db.SearchEntity
import io.github.wkoller.pollenplot.data.db.SearchHit
import io.github.wkoller.pollenplot.data.db.toDomain
import io.github.wkoller.pollenplot.data.db.toEntity
import io.github.wkoller.pollenplot.data.photos.StoredPhoto
import io.github.wkoller.pollenplot.domain.assistant.DraftedCare
import io.github.wkoller.pollenplot.domain.garden.GardenPlant
import io.github.wkoller.pollenplot.domain.garden.PlotLayout
import io.github.wkoller.pollenplot.domain.garden.Zone
import io.github.wkoller.pollenplot.domain.garden.ZoneKind
import io.github.wkoller.pollenplot.domain.garden.ZoneRect
import io.github.wkoller.pollenplot.domain.id.BoxBp
import io.github.wkoller.pollenplot.domain.id.Candidate
import io.github.wkoller.pollenplot.domain.id.DecidedFind
import io.github.wkoller.pollenplot.domain.id.DetectionStatus
import io.github.wkoller.pollenplot.domain.id.FoundMerge
import io.github.wkoller.pollenplot.domain.id.IdHistory
import io.github.wkoller.pollenplot.domain.id.IdSource
import io.github.wkoller.pollenplot.domain.id.PhotoOrigin
import io.github.wkoller.pollenplot.domain.plants.CareResolver
import io.github.wkoller.pollenplot.domain.plants.EcoRole
import io.github.wkoller.pollenplot.domain.plants.KnowledgeBase
import io.github.wkoller.pollenplot.domain.semantic.GardenGraph
import io.github.wkoller.pollenplot.domain.semantic.JsonLd
import io.github.wkoller.pollenplot.domain.semantic.MeaningMatch
import io.github.wkoller.pollenplot.domain.semantic.SearchText
import io.github.wkoller.pollenplot.domain.semantic.Triple
import io.github.wkoller.pollenplot.domain.wildlife.Behaviour
import io.github.wkoller.pollenplot.domain.wildlife.FaunaBase
import io.github.wkoller.pollenplot.domain.wildlife.LifeGroup
import io.github.wkoller.pollenplot.domain.wildlife.Sighting
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** SQLite allows a limited number of arguments in one query, so long lists are looked up in parts. */
private const val MAX_QUERY_ARGS = 500

/**
 * Zones, plants, sightings and photos found for review. Every write also updates the search index, so "Search your garden"
 * always matches what is stored, and every record can be exported as linked data.
 */
class GardenRepository(
    private val db: PollenplotDatabase,
    private val clock: Clock,
    private val knowledge: suspend () -> KnowledgeBase,
    /** The garden's state and weed lists, which some badges in the search index depend on. */
    private val locality: suspend () -> Locality,
    /** The animal knowledge base, for sightings in the search index and the export. */
    private val fauna: suspend () -> FaunaBase = { FaunaBase(emptyList()) },
) {
    private val zones = db.zoneDao()
    private val plants = db.plantDao()
    private val search = db.searchDao()
    private val photos = db.photoDao()
    private val detections = db.detectionDao()
    private val flowering = db.floweringDao()
    private val scanned = db.scannedMediaDao()
    private val embeddings = db.embeddingDao()
    private val sightings = db.sightingDao()
    private val drafts = db.careDraftDao()
    private val layoutLock = Mutex()

    val zoneList: Flow<List<Zone>> = zones.observeAll().map { list -> list.map { it.toDomain() } }
    val plantList: Flow<List<GardenPlant>> = combine(plants.observeAll(), plants.observeZones()) { list, places ->
        val placesOf = places.groupBy { it.plantId }
        list.map { it.toDomain(placesOf[it.id].orEmpty()) }
    }

    /** A stored plant with the zones it grows in. */
    private suspend fun PlantEntity.full(): GardenPlant = toDomain(plants.placesOf(id))

    private suspend fun allPlants(): List<GardenPlant> {
        val placesOf = plants.allZones().groupBy { it.plantId }
        return plants.all().map { it.toDomain(placesOf[it.id].orEmpty()) }
    }

    /** Stores a plant and the zones it grows in, leaving out a zone that is no longer in the garden. */
    private suspend fun store(plant: GardenPlant, createdAt: Long, updatedAt: Long) {
        plants.upsert(plant.toEntity(createdAt, updatedAt))
        plants.deleteZones(plant.id)
        plants.insertZones(plant.zoneIds.distinct().filter { zones.get(it) != null }.map { PlantZoneEntity(plant.id, it, plant.counts[it]) })
    }

    private fun now() = clock.millis()

    suspend fun zone(id: String): Zone? = zones.get(id)?.toDomain()

    suspend fun plant(id: String): GardenPlant? = plants.get(id)?.full()

    /** Adds a zone in the first free spot on the canvas and returns it. */
    suspend fun addZone(name: String, kind: ZoneKind): Zone {
        val existing = zones.all().map { it.toDomain().rect }
        val zone = Zone(UUID.randomUUID().toString(), name.trim(), kind, PlotLayout.placeNew(existing))
        val time = now()
        db.withTransaction {
            zones.upsert(zone.toEntity(time, time))
            index(zone)
        }
        return zone
    }

    /**
     * Adds zones and structures at once, in one transaction, placed by [place] around what the Plot holds already, so
     * nothing added meanwhile can take their places. [place] is given the rectangles taken and returns the new zones
     * and structures with theirs.
     */
    suspend fun addLayout(place: (taken: List<ZoneRect>) -> Pair<List<Zone>, List<Structure>>): Pair<List<Zone>, List<Structure>> = layoutLock.withLock {
        db.withTransaction {
            val taken = zones.all().map { it.toDomain().rect } + db.structureDao().all().map { it.toDomain().rect }
            val (newZones, newStructures) = place(taken)
            val time = now()
            newZones.forEach { zone ->
                zones.upsert(zone.toEntity(time, time))
                index(zone)
            }
            newStructures.forEach { db.structureDao().upsert(it.toEntity(time, time)) }
            newZones to newStructures
        }
    }

    /** Saves changes to a zone. A new name is also written into the search text of the plants in it. */
    suspend fun updateZone(zone: Zone) {
        val old = zones.get(zone.id) ?: return
        db.withTransaction {
            zones.upsert(zone.toEntity(old.createdAt, now()))
            index(zone)
            if (old.name != zone.name) plants.inZone(zone.id).forEach { index(it.full()) }
        }
    }

    /** Puts a zone at [rect], snapped to the grid, and returns where it was, for a move that is undone. */
    suspend fun moveZone(id: String, rect: ZoneRect): ZoneRect? = adjustZone(id) { rect }

    /**
     * Changes a zone's place or size starting from where it is now, so quick taps on the move and resize buttons build
     * on each other instead of each starting from an older position. The result snaps to the grid. Returns where the
     * zone was before.
     */
    suspend fun adjustZone(id: String, change: (ZoneRect) -> ZoneRect): ZoneRect? = layoutLock.withLock {
        val zone = zone(id) ?: return@withLock null
        updateZone(zone.copy(rect = PlotLayout.snapped(change(zone.rect))))
        zone.rect
    }

    /** The structures on the Plot, the first added first. */
    val structureList: Flow<List<Structure>> = db.structureDao().observeAll().map { list -> list.map { it.toDomain() } }

    /**
     * Adds a structure of [kind] at its usual size, placed clear of the zones and the other structures. A blank
     * [name] is not kept: the caller gives the kind's own name instead.
     */
    suspend fun addStructure(name: String, kind: StructureKind): Structure = layoutLock.withLock {
        val taken = zones.all().map { it.toDomain().rect } + db.structureDao().all().map { it.toDomain().rect }
        val structure = Structure(UUID.randomUUID().toString(), name.trim(), kind, rect = PlotLayout.placeNew(taken, kind.widthCm, kind.heightCm))
        val time = now()
        db.structureDao().upsert(structure.toEntity(time, time))
        structure
    }

    suspend fun updateStructure(structure: Structure) {
        val old = db.structureDao().get(structure.id) ?: return
        db.structureDao().upsert(structure.copy(rect = PlotLayout.snapped(structure.rect)).toEntity(old.createdAt, now()))
    }

    /** Changes a structure's place or size from where it is now, snapped to the grid, and returns where it was. */
    suspend fun adjustStructure(id: String, change: (ZoneRect) -> ZoneRect): ZoneRect? = layoutLock.withLock {
        val structure = db.structureDao().get(id)?.toDomain() ?: return@withLock null
        updateStructure(structure.copy(rect = change(structure.rect)))
        structure.rect
    }

    suspend fun deleteStructure(id: String) = db.structureDao().delete(id)

    /** Puts back a structure that was deleted, for Undo. */
    suspend fun restoreStructure(structure: Structure) {
        val time = now()
        db.structureDao().upsert(structure.toEntity(time, time))
    }

    /** Removes a zone. Its plants stay in the garden, in their other zones or without one. */
    suspend fun deleteZone(id: String) = db.withTransaction {
        val affected = plants.inZone(id).map { it.full() }
        // The zone's water features go with it, so their entries leave the search index too.
        db.habitatDao().waterIdsIn(id).forEach { search.delete(it) }
        zones.delete(id)
        search.delete(id)
        affected.forEach { index(it.copy(zoneIds = it.zoneIds - id)) }
    }

    suspend fun addPlant(
        speciesName: String?,
        customName: String?,
        zoneId: String?,
        quantity: Int = 1,
        plantedOn: LocalDate? = null,
    ): GardenPlant = addPlants(speciesName, customName, listOfNotNull(zoneId), each = false, quantity, plantedOn).first()

    /**
     * Adds a plant to several zones at once: one record growing in all of [zoneIds], or with [each] a record of its own
     * in every zone. [counts] are how many go in each zone when the user counted zone by zone; otherwise [quantity] is
     * how many there are in all, or with [each] how many go in each zone.
     */
    suspend fun addPlants(
        speciesName: String?,
        customName: String?,
        zoneIds: List<String>,
        each: Boolean,
        quantity: Int = 1,
        plantedOn: LocalDate? = null,
        thumbnail: String? = null,
        counts: Map<String, Int>? = null,
    ): List<GardenPlant> = db.withTransaction {
        val time = now()
        GardenPlant.plantings(zoneIds, each, quantity, counts).map { placed ->
            val plant = GardenPlant(
                UUID.randomUUID().toString(), speciesName, customName?.trim()?.ifBlank { null }, placed.zoneIds, placed.quantity, plantedOn,
                thumbnail = thumbnail, counts = placed.counts,
            )
            store(plant, time, time)
            index(plant)
            plant
        }.also {
            // Every plant added is kept in the user's library, to be added again elsewhere without looking it up.
            db.libraryDao().remember(speciesName, customName, thumbnail, time)
        }
    }

    /** Puts a plant in the search index again, after the records kept under it, such as its harvests, change. */
    suspend fun reindexPlant(id: String) = db.withTransaction { plants.get(id)?.full()?.let { index(it) } }

    /**
     * Saves an edited plant, and says whether it did: a plant removed in the meantime is not brought back. A plant
     * that stops growing keeps the day it ended, today unless a day was given; one brought back to growing loses it.
     */
    suspend fun updatePlant(plant: GardenPlant): Boolean {
        val old = plants.get(plant.id) ?: return false
        val ended = when {
            plant.status == PlantStatus.GROWING -> plant.copy(endedOn = null)
            plant.endedOn == null -> plant.copy(endedOn = LocalDate.now(clock))
            else -> plant
        }
        db.withTransaction {
            store(ended, old.createdAt, now())
            index(plant)
        }
        return true
    }

    suspend fun deletePlant(id: String) = db.withTransaction {
        // The plant's problems go with it, so their entries leave the search index too.
        db.problemDao().idsFor(id).forEach { search.delete(it) }
        plants.delete(id)
        search.delete(id)
    }

    /**
     * Keeps a photo and the plants found in it. Each region becomes a detection that waits for review, with its
     * suggestions in rank order.
     */
    suspend fun recordPhoto(
        photo: StoredPhoto,
        origin: PhotoOrigin,
        takenAt: Instant,
        drafts: List<DetectionDraft>,
        latE7: Int? = null,
        lonE7: Int? = null,
        contentHash: String? = null,
    ): List<DetectionRecord> = db.withTransaction {
        val time = now()
        photos.insert(PhotoEntity(photo.id, photo.path, photo.width, photo.height, origin.name, takenAt.toEpochMilli(), time, latE7, lonE7, contentHash))
        insertDetections(photo.id, takenAt, drafts, time)
    }

    /** Adds finds to a photo already kept, such as a part of it an assistant pointed to that the models had not found. */
    suspend fun addDetections(photoId: String, drafts: List<DetectionDraft>): List<DetectionRecord> = db.withTransaction {
        val photo = photos.get(photoId) ?: return@withTransaction emptyList()
        insertDetections(photoId, Instant.ofEpochMilli(photo.takenAt), drafts, now())
    }

    private suspend fun insertDetections(photoId: String, takenAt: Instant, drafts: List<DetectionDraft>, time: Long): List<DetectionRecord> = drafts.map { draft ->
        val id = UUID.randomUUID().toString()
        detections.insert(
            DetectionEntity(
                id, photoId, draft.box.left, draft.box.top, draft.box.right, draft.box.bottom, draft.thumbnail, draft.flowering,
                DetectionStatus.NEEDS_REVIEW.name, null, time, draft.group.name,
            ),
        )
        detections.insertCandidates(
            draft.candidates.mapIndexed { rank, c -> CandidateEntity(id, rank, c.label, c.speciesName, c.scoreBp, c.sources.joinToString(",") { it.name }, c.common) },
        )
        DetectionRecord(id, photoId, draft.box, draft.thumbnail, draft.flowering, DetectionStatus.NEEDS_REVIEW, null, draft.candidates, takenAt, draft.group)
    }

    /** Says where photos came from, such as photos shared with an assistant that are now done with. */
    suspend fun setPhotoOrigin(photoIds: List<String>, origin: PhotoOrigin) {
        if (photoIds.isNotEmpty()) photos.setOrigin(photoIds, origin.name)
    }

    /**
     * Lets go of a photo shared with an assistant whose round was removed, with its finds, when none of them was added
     * to the garden. Returns the files to delete: the photo and its cut-outs.
     */
    suspend fun discardAssistantPhoto(photoId: String): List<String> = db.withTransaction {
        val photo = photos.get(photoId) ?: return@withTransaction emptyList()
        val finds = detections.inPhoto(photoId)
        if (photo.origin != PhotoOrigin.ASSISTANT.name || finds.any { it.status == DetectionStatus.CONFIRMED.name }) return@withTransaction emptyList()
        photos.delete(photoId)
        listOf(photo.path) + finds.map { it.thumbnail }
    }

    /** When a kept photo was taken. */
    suspend fun photoTakenAt(id: String): Instant? = photos.get(id)?.let { Instant.ofEpochMilli(it.takenAt) }

    suspend fun photo(id: String): StoredPhoto? = photos.get(id)?.let { StoredPhoto(it.id, it.path, it.width, it.height) }

    /** The photo already kept with the picture [contentHash] was made from, so the same picture is not kept twice. */
    suspend fun photoWithHash(contentHash: String): StoredPhoto? = photos.withHash(contentHash)?.let { StoredPhoto(it.id, it.path, it.width, it.height) }

    /** Every find in a photo, decided or not, from the left of the photo to the right. */
    suspend fun findsInPhoto(photoId: String): List<DetectionRecord> = detections.inPhoto(photoId).map { record(it) }

    /**
     * Makes one of the plants waiting for review in a photo that the models now name as the same plant, as
     * [FoundMerge] does when a photo is first looked at. The accurate pack and Gemma 4 change suggestions after that,
     * so two finds they have brought to agree are one card. Returns how many finds were folded into others.
     */
    suspend fun mergePending(photoId: String): Int = db.withTransaction {
        val pending = findsInPhoto(photoId).filter { it.status == DetectionStatus.NEEDS_REVIEW && it.group == LifeGroup.PLANT }
        if (pending.size < 2) return@withTransaction 0
        val folded = linkedMapOf<String, MutableList<DetectionRecord>>()
        FoundMerge.merge(
            pending,
            box = { it.box },
            candidates = { it.candidates },
            fold = { kept, other -> kept.also { folded.getOrPut(it.id) { mutableListOf() } += other } },
            max = pending.size,
        )
        fold(folded)
    }

    /**
     * Keeps one find for a photo the user says shows one plant: the one the models are surest of, with the other
     * finds' suggestions after its own. Returns how many finds were folded into it.
     */
    suspend fun keepOne(photoId: String): Int = db.withTransaction {
        val pending = findsInPhoto(photoId).filter { it.status == DetectionStatus.NEEDS_REVIEW && it.group == LifeGroup.PLANT }
            .sortedByDescending { it.candidates.firstOrNull()?.scoreBp ?: -1 }
        if (pending.size < 2) return@withTransaction 0
        val kept = pending.first()
        val others = pending.drop(1)
        val suggestions = (kept.candidates + others.flatMap { it.candidates }.sortedByDescending { it.scoreBp })
            .distinctBy(FoundMerge::key).take(MAX_SUGGESTIONS)
        replaceCandidates(kept.id, suggestions)
        fold(mapOf(kept.id to others))
    }

    /** Removes the finds folded into each kept one, which keeps the flowers seen on any of them. */
    private suspend fun fold(folded: Map<String, List<DetectionRecord>>): Int {
        folded.forEach { (keptId, others) ->
            if (others.any { it.flowering }) detections.setFlowering(keptId, true)
            others.forEach { detections.delete(it.id) }
        }
        return folded.values.sumOf { it.size }
    }

    /** Where a photo came from, such as the camera or a walk away from home. */
    suspend fun photoOrigin(id: String): PhotoOrigin? = photos.get(id)?.origin?.let { name -> PhotoOrigin.entries.firstOrNull { it.name == name } }

    /** How many plants found in photos wait for review. */
    val pendingReviewCount: Flow<Int> = detections.observePendingCount()

    /** The photos with plants waiting for review, the most recently taken first. */
    val pendingReviewPhotos: Flow<List<String>> = detections.observePendingPhotoIds()

    /** These photos with every plant found in each, in the order given, updated as each plant is reviewed. */
    fun photosForReview(photoIds: List<String>): Flow<List<PhotoReview>> =
        if (photoIds.isEmpty()) {
            flowOf(emptyList())
        } else {
            detections.observeForPhotos(photoIds).map { list ->
                val byPhoto = list.groupBy { it.photoId }
                val kept = photos.getAll(photoIds).associateBy { it.id }
                photoIds.mapNotNull { id ->
                    val photo = kept[id] ?: return@mapNotNull null
                    PhotoReview(
                        StoredPhoto(photo.id, photo.path, photo.width, photo.height),
                        Instant.ofEpochMilli(photo.takenAt),
                        byPhoto[id].orEmpty().map { record(it) },
                    )
                }
            }
        }

    /** The gallery photos among [mediaIds] that no scan has looked at yet. */
    suspend fun unscanned(mediaIds: List<Long>): List<Long> {
        val known = mediaIds.chunked(MAX_QUERY_ARGS).flatMap { scanned.known(it) }.toSet()
        return mediaIds.filterNot { it in known }
    }

    /** Remembers that a scan has looked at a gallery photo, and what it found. */
    suspend fun recordScan(mediaId: Long, takenAt: Instant, outcome: ScanOutcome, photoId: String?, accurate: Boolean = false) =
        scanned.upsert(ScannedMediaEntity(mediaId, takenAt.toEpochMilli(), now(), outcome.name, photoId, accurate))

    /** Gallery photos the quick model saw no plant in, for the accurate pack to look at again, the newest first. */
    suspend fun mediaToRecheck(limit: Int): List<Pair<Long, Instant>> =
        scanned.toRecheck(limit).map { it.mediaId to Instant.ofEpochMilli(it.takenAt) }

    /** Plants waiting for review that [source] has not suggested names for yet. */
    suspend fun pendingWithout(source: IdSource): List<DetectionRecord> = detections.pendingWithout(source.name).map { record(it) }

    /** Gives a plant waiting for review a new list of suggestions, best first. */
    suspend fun replaceCandidates(detectionId: String, candidates: List<Candidate>) = db.withTransaction {
        detections.deleteCandidates(detectionId)
        detections.insertCandidates(
            candidates.mapIndexed { rank, c -> CandidateEntity(detectionId, rank, c.label, c.speciesName, c.scoreBp, c.sources.joinToString(",") { it.name }, c.common) },
        )
        detections.touch(detectionId)
    }

    /** The care Gemma 4 drafted for a plant, and whether the user kept it; null when there is none. */
    fun careDraft(plantId: String): Flow<Pair<DraftedCare, Boolean>?> = drafts.observe(plantId).map { entity ->
        entity?.let { runCatching { DraftedCare.fromJson(it.json) }.getOrNull()?.let { draft -> draft to it.kept } }
    }

    suspend fun saveCareDraft(plantId: String, draft: DraftedCare) = drafts.upsert(CareDraftEntity(plantId, draft.toJson(), now()))

    suspend fun keepCareDraft(plantId: String) = drafts.keep(plantId)

    suspend fun deleteCareDraft(plantId: String) = drafts.delete(plantId)

    /** Finds waiting for review that Gemma 4 has not given a second opinion on yet, the newest first. */
    suspend fun waitingForSecondOpinion(limit: Int): List<DetectionRecord> = detections.waitingForSecondOpinion(limit).map { record(it) }

    /** Records that a find has had its second opinion, with its suggestions weighed again when there was one. */
    suspend fun recordSecondOpinion(detectionId: String, candidates: List<Candidate>?) = db.withTransaction {
        if (candidates != null) replaceCandidates(detectionId, candidates)
        detections.markSecondOpinion(detectionId)
    }

    suspend fun detection(id: String): DetectionRecord? = detections.get(id)?.let { record(it) }

    /** The plants found in one photo, updated as each is reviewed. */
    fun detectionsInPhoto(photoId: String): Flow<List<DetectionRecord>> =
        detections.observeForPhoto(photoId).map { list -> list.map { record(it) } }

    /** The finds added to a plant, with the photos they came from, the most recently taken first. */
    fun findsOf(plantId: String): Flow<List<DetectionRecord>> =
        detections.observeForPlant(plantId).map { list -> list.map { record(it) } }

    private suspend fun record(entity: DetectionEntity): DetectionRecord {
        val takenAt = photos.get(entity.photoId)?.takenAt?.let(Instant::ofEpochMilli) ?: Instant.ofEpochMilli(entity.createdAt)
        val candidates = detections.candidates(entity.id).map { c ->
            Candidate(c.label, c.speciesName, c.scoreBp, c.sources.split(',').mapNotNull { name -> IdSource.entries.firstOrNull { it.name == name } }.toSet(), c.common)
        }
        return DetectionRecord(
            entity.id, entity.photoId, BoxBp(entity.leftBp, entity.topBp, entity.rightBp, entity.bottomBp), entity.thumbnail, entity.flowering,
            DetectionStatus.entries.firstOrNull { it.name == entity.status } ?: DetectionStatus.NEEDS_REVIEW, entity.plantId, candidates, takenAt,
            LifeGroup.of(entity.lifeGroup) ?: LifeGroup.PLANT, entity.sightingId,
        )
    }

    /** Makes a detection a new plant in the garden, with its cut-out as the plant's picture. */
    suspend fun confirmDetection(
        detectionId: String,
        speciesName: String?,
        customName: String?,
        zoneId: String?,
        quantity: Int = 1,
        flowering: Boolean,
    ): GardenPlant = confirmDetectionIn(detectionId, speciesName, customName, listOfNotNull(zoneId), each = false, quantity, flowering)

    /**
     * Makes a detection a new plant growing in all of [zoneIds], or with [each] a plant of its own in every zone. Each
     * takes the cut-out as its picture; the photo joins the first, which is returned. [quantity] and [counts] are as
     * for [addPlants]: how many in all, or with [each] in every zone, and how many in each zone when counted zone by zone.
     */
    suspend fun confirmDetectionIn(
        detectionId: String,
        speciesName: String?,
        customName: String?,
        zoneIds: List<String>,
        each: Boolean,
        quantity: Int = 1,
        flowering: Boolean,
        counts: Map<String, Int>? = null,
        recordChoice: Boolean = true,
    ): GardenPlant = db.withTransaction {
        val detection = detection(detectionId) ?: error("No detection $detectionId")
        val plant = addPlants(speciesName, customName, zoneIds, each, quantity, thumbnail = detection.thumbnail, counts = counts).first()
        detections.setStatus(detectionId, DetectionStatus.CONFIRMED.name, plant.id, null)
        if (recordChoice) recordChoice(detection, speciesName, plant.customName)
        if (flowering) recordFlowering(plant.id, detection)
        plant
    }

    /**
     * Adds a detection's photo to a plant already in the garden, instead of adding the plant twice. Without
     * [recordChoice], the plant's name is not counted as the user's answer to the models' suggestions, as for a name an
     * assistant gave that the user let stand.
     */
    suspend fun attachDetection(detectionId: String, plantId: String, flowering: Boolean, recordChoice: Boolean = true) = db.withTransaction {
        val detection = detection(detectionId) ?: return@withTransaction
        val plant = plants.get(plantId) ?: return@withTransaction
        detections.setStatus(detectionId, DetectionStatus.CONFIRMED.name, plantId, null)
        if (recordChoice) recordChoice(detection, plant.speciesName, plant.customName)
        if (plant.thumbnail == null) plants.upsert(plant.copy(thumbnail = detection.thumbnail, updatedAt = now()))
        if (flowering) recordFlowering(plantId, detection)
    }

    /**
     * Records what the user said a find is: the species, or else the name as it was given, and where that stood among
     * the suggestions. A find added with no name at all records nothing.
     */
    private suspend fun recordChoice(detection: DetectionRecord, speciesName: String?, name: String?) {
        val label = speciesName ?: name?.trim()?.ifBlank { null } ?: return
        val key = KnowledgeBase.normalise(label)
        val rank = detection.candidates.indexOfFirst { FoundMerge.key(it) == key || KnowledgeBase.normalise(it.label) == key }
        detections.setChoice(detection.id, label, speciesName, rank.takeIf { it >= 0 })
    }

    /**
     * What the user's decisions so far say about the models' suggestions: each find added or turned down, with the
     * name the models had put first.
     */
    suspend fun idHistory(): IdHistory = IdHistory(
        detections.decided().mapNotNull { row ->
            when (row.status) {
                DetectionStatus.REJECTED.name -> DecidedFind(row.speciesName ?: row.label, null)
                else -> row.chosenLabel?.let { DecidedFind(row.speciesName ?: row.label, it, row.chosenSpecies) }
            }
        },
    )

    /**
     * Says a find shows something of another [group], such as an animal where a plant was looked for, and gives it
     * that group's [candidates], best first. It waits for review again.
     */
    suspend fun regroupDetection(detectionId: String, group: LifeGroup, candidates: List<Candidate>) = db.withTransaction {
        val entity = detections.get(detectionId) ?: return@withTransaction
        if (entity.status == DetectionStatus.CONFIRMED.name || entity.status == DetectionStatus.SAVED.name) return@withTransaction
        detections.setGroup(detectionId, group.name)
        detections.setStatus(detectionId, DetectionStatus.NEEDS_REVIEW.name, null, null)
        replaceCandidates(detectionId, candidates)
    }

    /**
     * Changes what a plant in the garden is, when it was added under the wrong name: to [speciesName], or to a
     * [typedName] the knowledge base does not have. A nickname the user gave a known plant is kept. The finds added
     * to the plant keep the suggestions they had and take the new name as the user's choice, so the same mistake is
     * corrected next time.
     */
    suspend fun changeSpecies(plantId: String, speciesName: String?, typedName: String?) = db.withTransaction {
        val old = plants.get(plantId)?.full() ?: return@withTransaction
        val typed = typedName?.trim()?.ifBlank { null }
        if (speciesName == null && typed == null) return@withTransaction
        val customName = if (speciesName == null) typed else old.customName.takeIf { old.speciesName != null }
        updatePlant(old.copy(speciesName = speciesName, customName = customName))
        detections.forPlant(plantId).forEach { recordChoice(record(it), speciesName, typed) }
    }

    /**
     * Gives each plant that was saved under a name the knowledge base did not know, such as a species a model named
     * before it had a record, that record once the knowledge base has it. Names the user made up are left alone, as
     * they match no scientific name. Returns how many plants were matched.
     */
    suspend fun rematchSpecies(kb: KnowledgeBase): Int = db.withTransaction {
        var matched = 0
        plants.all().map { it.full() }.forEach { plant ->
            val name = plant.customName?.takeIf { plant.speciesName == null } ?: return@forEach
            val species = kb.species(name) ?: return@forEach
            if (updatePlant(plant.copy(speciesName = species.name, customName = null))) matched++
        }
        val library = db.libraryDao()
        library.all().forEach { row ->
            val name = row.customName?.takeIf { row.speciesName == null } ?: return@forEach
            val species = kb.species(name) ?: return@forEach
            if (library.bySpecies(species.name) == null) library.upsert(row.copy(speciesName = species.name, customName = null, updatedAt = now()))
        }
        matched
    }

    /** Marks a detection as not a plant. */
    suspend fun rejectDetection(detectionId: String) = detections.setStatus(detectionId, DetectionStatus.REJECTED.name, null, null)

    /** Marks several detections as not a plant or not wildlife, in one transaction. */
    suspend fun rejectDetections(detectionIds: Collection<String>) = db.withTransaction {
        detectionIds.forEach { rejectDetection(it) }
    }

    /**
     * Adds several detections at once, all to [zoneId], in one transaction. A plant whose species already grows in that
     * zone, in [growing] (species name to plant id) or added earlier in the batch, gets the photo rather than a second
     * plant.
     */
    suspend fun confirmDetections(adds: List<BatchAdd>, zoneId: String?, growing: Map<String, String>) = db.withTransaction {
        val inZone = growing.toMutableMap()
        adds.forEach { add ->
            when (add) {
                is BatchAdd.Plant -> {
                    val existing = add.speciesName?.let(inZone::get)
                    if (existing != null) {
                        attachDetection(add.detectionId, existing, add.flowering)
                    } else {
                        val plant = confirmDetection(add.detectionId, add.speciesName, add.customName, zoneId, flowering = add.flowering)
                        add.speciesName?.let { inZone[it] = plant.id }
                    }
                }
                is BatchAdd.Sighting -> confirmSighting(add.detectionId, add.speciesName, add.label, add.group, zoneId, plantIds = emptyList(), behaviours = emptySet())
            }
        }
    }

    /** Puts finds that were added back in review, with no choice recorded, as an import that is undone leaves them. */
    suspend fun unconfirm(detectionIds: Collection<String>) = db.withTransaction {
        detectionIds.forEach { id ->
            detections.setStatus(id, DetectionStatus.NEEDS_REVIEW.name, null, null)
            detections.setChoice(id, null, null, null)
        }
    }

    /** Puts a detection marked as not a plant back in review. */
    suspend fun reopenDetection(detectionId: String) = db.withTransaction {
        val entity = detections.get(detectionId) ?: return@withTransaction
        if (entity.status == DetectionStatus.REJECTED.name) detections.setStatus(detectionId, DetectionStatus.NEEDS_REVIEW.name, null, null)
    }

    /**
     * The animals and fungi already recorded in the garden, by scientific name. An animal seen here before is likelier
     * to be the one in the next photo, as a plant growing here is.
     */
    /** Every sighting with the plants it was on. */
    private suspend fun allSightings(): List<Sighting> {
        val plantsOf = sightings.allPlants().groupBy({ it.sightingId }, { it.plantId })
        return sightings.all().map { it.toDomain(plantsOf[it.id].orEmpty()) }
    }

    /** Stores a sighting and the plants it was on, leaving out a plant that is no longer in the garden. */
    private suspend fun store(sighting: Sighting, createdAt: Long, updatedAt: Long) {
        sightings.upsert(sighting.toEntity(createdAt, updatedAt))
        sightings.deletePlants(sighting.id)
        sightings.insertPlants(sighting.plantIds.distinct().filter { plants.get(it) != null }.map { SightingPlantEntity(sighting.id, it) })
    }

    suspend fun sightedSpecies(): Set<String> = sightings.all().mapNotNull { it.speciesName }.toSet()

    /** Every sighting, the most recent first. */
    val sightingList: Flow<List<Sighting>> = combine(sightings.observeAll(), sightings.observePlants()) { list, on ->
        val plantsOf = on.groupBy({ it.sightingId }, { it.plantId })
        list.map { it.toDomain(plantsOf[it.id].orEmpty()) }
    }

    suspend fun sighting(id: String): Sighting? = sightings.get(id)?.toDomain(sightings.plantsOf(id))

    /** Records an animal or fungus seen in the garden. */
    suspend fun addSighting(sighting: Sighting) = db.withTransaction {
        val time = now()
        store(sighting, time, time)
        index(sighting)
    }

    suspend fun updateSighting(sighting: Sighting) = db.withTransaction {
        val existing = sightings.get(sighting.id) ?: return@withTransaction
        store(sighting, existing.createdAt, now())
        index(sighting)
    }

    suspend fun deleteSighting(id: String) = db.withTransaction {
        sightings.delete(id)
        search.delete(id)
    }

    /** Records an animal seen without a photo, such as a kookaburra heard calling. */
    suspend fun recordSighting(
        speciesName: String?,
        label: String,
        group: LifeGroup,
        zoneId: String?,
        plantIds: List<String>,
        behaviours: Set<Behaviour>,
        count: Int,
        seenAt: Instant,
        notes: String,
    ): Sighting {
        val sighting = Sighting(
            id = UUID.randomUUID().toString(),
            speciesName = speciesName,
            label = label.trim(),
            group = speciesName?.let { fauna().animal(it)?.group } ?: group,
            zoneId = zoneId,
            plantIds = plantIds,
            behaviours = behaviours,
            count = count.coerceAtLeast(1),
            photoId = null,
            thumbnail = null,
            seenAt = seenAt,
            notes = notes.trim(),
        )
        addSighting(sighting)
        return sighting
    }

    /** Makes a detection a sighting, with the photo, its cut-out and when the photo was taken. */
    suspend fun confirmSighting(
        detectionId: String,
        speciesName: String?,
        label: String,
        group: LifeGroup,
        zoneId: String?,
        plantIds: List<String>,
        behaviours: Set<Behaviour>,
        count: Int = 1,
    ): Sighting = db.withTransaction {
        val detection = detection(detectionId) ?: error("No detection $detectionId")
        val sighting = Sighting(
            id = UUID.randomUUID().toString(),
            speciesName = speciesName,
            label = label,
            // The user may have chosen an animal of another group than the camera was set to.
            group = speciesName?.let { fauna().animal(it)?.group } ?: group,
            zoneId = zoneId,
            plantIds = plantIds,
            behaviours = behaviours,
            count = count,
            photoId = detection.photoId,
            thumbnail = detection.thumbnail,
            seenAt = detection.takenAt,
            notes = "",
        )
        addSighting(sighting)
        detections.setStatus(detectionId, DetectionStatus.CONFIRMED.name, null, sighting.id)
        recordChoice(detection, speciesName, label)
        sighting
    }

    /** How much a plant's history holds: its photos, days in flower, harvests, problems and care records. */
    suspend fun historyOf(plantId: String): PlantHistory = db.withTransaction {
        PlantHistory(
            photos = detections.forPlant(plantId).size,
            flowering = flowering.forPlant(plantId).size,
            harvests = db.harvestDao().countFor(plantId),
            problems = db.problemDao().idsFor(plantId).size,
            care = db.potDao().eventCountFor(plantId),
        )
    }

    suspend fun floweringOf(plantId: String): List<LocalDate> = flowering.forPlant(plantId).map { LocalDate.ofEpochDay(it.observedOnEpochDay) }

    /** Every time a plant was seen flowering, in a photo or by the user, as the plant and the day, the oldest first. */
    val floweringList: Flow<List<Pair<String, LocalDate>>> = flowering.observeAll().map { list -> list.map { it.plantId to LocalDate.ofEpochDay(it.observedOnEpochDay) } }

    /** The days one plant was seen in flower, the newest first, for its page. */
    fun floweringRecords(plantId: String): Flow<List<FloweringRecord>> = flowering.observePlant(plantId).map { list -> list.map { it.toRecord() } }

    /**
     * Records that the user saw a plant in flower on [day]. A day already recorded for the plant, from a photo or
     * by the user, is not recorded twice, and null is returned.
     */
    suspend fun recordFlowering(plantId: String, day: LocalDate): FloweringRecord? = db.withTransaction {
        if (plants.get(plantId) == null || flowering.onDay(plantId, day.toEpochDay()) != null) return@withTransaction null
        val entity = FloweringEntity(UUID.randomUUID().toString(), plantId, day.toEpochDay(), null, FloweringRecord.USER)
        flowering.insert(entity)
        entity.toRecord()
    }

    suspend fun removeFlowering(id: String) = flowering.delete(id)

    /** Puts back a day that was removed, as it was, when the user undoes the removal. */
    suspend fun restoreFlowering(record: FloweringRecord) = db.withTransaction {
        if (plants.get(record.plantId) == null) return@withTransaction
        flowering.insert(FloweringEntity(record.id, record.plantId, record.day.toEpochDay(), record.photoId, record.source))
    }

    private suspend fun recordFlowering(plantId: String, detection: DetectionRecord) {
        val day = detection.takenAt.atZone(clock.zone).toLocalDate()
        flowering.insert(FloweringEntity(UUID.randomUUID().toString(), plantId, day.toEpochDay(), detection.photoId, FloweringRecord.PHOTO))
    }

    private fun FloweringEntity.toRecord() = FloweringRecord(id, plantId, LocalDate.ofEpochDay(observedOnEpochDay), photoId, source)

    /** Makes a find's cut-out the plant's picture. The find must be one of the plant's own. */
    suspend fun setPicture(plantId: String, detectionId: String) = db.withTransaction {
        val plant = plants.get(plantId) ?: return@withTransaction
        val find = detections.get(detectionId)?.takeIf { it.plantId == plantId } ?: return@withTransaction
        plants.upsert(plant.copy(thumbnail = find.thumbnail, updatedAt = now()))
    }

    /**
     * Moves a find that was added to the wrong plant to [plantId]. The day it showed the plant in flower moves with
     * it, the plant it leaves takes the picture of another of its finds if this one was its picture, and the plant it
     * joins takes this picture if it had none.
     */
    suspend fun moveDetection(detectionId: String, plantId: String) = db.withTransaction {
        val entity = detections.get(detectionId) ?: return@withTransaction
        val from = entity.plantId ?: return@withTransaction
        val to = plants.get(plantId) ?: return@withTransaction
        if (from == plantId) return@withTransaction
        detections.setStatus(detectionId, DetectionStatus.CONFIRMED.name, plantId, null)
        recordChoice(record(entity), to.speciesName, to.customName)
        flowering.movePhoto(entity.photoId, from, plantId)
        val time = now()
        plants.get(from)?.takeIf { it.thumbnail == entity.thumbnail }?.let { left ->
            plants.upsert(left.copy(thumbnail = detections.forPlant(from).firstOrNull()?.thumbnail, updatedAt = time))
        }
        if (to.thumbnail == null) plants.upsert(to.copy(thumbnail = entity.thumbnail, updatedAt = time))
    }

    /**
     * Finds records whose words start with each word of [query]. The words are reduced to letters and digits, so
     * nothing the user types can break the search syntax.
     */
    suspend fun search(query: String, limit: Int = 50): List<SearchHit> {
        val words = query.lowercase().split(Regex("""[^\p{L}\p{N}]+""")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        return search.search(words.joinToString(" ") { "$it*" }, limit)
    }

    /** Emits whenever the search index changes, so the meaning of changed records can be worked out again. */
    val searchChanges: Flow<Int> = search.observeChanges()

    /** The records whose meaning [model] has not worked out yet, or whose text has changed since, with their text. */
    suspend fun textsToEmbed(model: String): List<Pair<String, String>> {
        val known = embeddings.all(model).associate { it.recordId to it.textHash }
        return search.all().map { it.recordId to meaningText(it) }.filter { (id, text) -> known[id] != text.hashCode() }
    }

    suspend fun saveMeaning(recordId: String, model: String, text: String, vector: FloatArray) =
        embeddings.upsert(EmbeddingEntity(recordId, model, text.hashCode(), vector.toBytes()))

    /** Drops the meaning of records that are gone and of any other model. */
    suspend fun pruneMeanings(model: String) = embeddings.prune(model)

    suspend fun clearMeanings() = embeddings.clear()

    /** How close each record is to [query] in meaning, from 0 for unrelated to 1 for the same. */
    suspend fun meaningScores(model: String, query: FloatArray): Map<String, Float> =
        embeddings.all(model).associate { it.recordId to MeaningMatch.similarity(query, it.vector.toFloats()) }

    /** The search entries for [ids], in the order given. */
    suspend fun searchHits(ids: List<String>): List<SearchHit> {
        if (ids.isEmpty()) return emptyList()
        val byId = search.byIds(ids).associateBy { it.recordId }
        return ids.mapNotNull { byId[it] }
    }

    /** Rebuilds the whole search index, for example after the knowledge base, the garden's state or its weed lists change. */
    suspend fun reindexAll() = db.withTransaction {
        search.clear()
        zones.all().forEach { index(it.toDomain()) }
        allPlants().forEach { index(it) }
        allSightings().forEach { index(it) }
    }

    /** The eco-roles of a plant in this garden. */
    suspend fun rolesOf(plant: GardenPlant): List<EcoRole> {
        val kb = knowledge()
        val species = plant.speciesName?.let(kb::species) ?: return emptyList()
        return locality().roles(species, CareResolver.resolve(kb, species).care)
    }

    /** Every garden record as JSON-LD, using Darwin Core, schema.org and Pollenplot's own terms. */
    suspend fun exportJsonLd(): String = JsonLd.document(triples()).toString()

    /** Every garden record as linked data: zones, plants, the days they were seen in flower, and sightings. */
    suspend fun triples(): List<Triple> {
        val kb = knowledge()
        val triples = mutableListOf<Triple>()
        zones.all().forEach { triples += GardenGraph.zone(it.toDomain()) }
        db.structureDao().all().forEach { triples += GardenGraph.structure(it.toDomain()) }
        allPlants().forEach { plant ->
            triples += GardenGraph.plant(plant, plant.speciesName?.let(kb::species), rolesOf(plant))
        }
        flowering.all().forEach { triples += GardenGraph.flowering(it.id, it.plantId, LocalDate.ofEpochDay(it.observedOnEpochDay), it.photoId != null) }
        val animals = fauna()
        allSightings().forEach { sighting ->
            triples += GardenGraph.sighting(sighting, (sighting.speciesName ?: sighting.label).let(animals::animal))
        }
        return triples
    }

    private suspend fun index(zone: Zone) {
        val doc = SearchText.zone(zone)
        search.replace(SearchEntity(recordId = doc.id, kind = doc.kind.name, title = doc.title, body = doc.body))
    }

    private suspend fun index(sighting: Sighting) {
        val animal = (sighting.speciesName ?: sighting.label).let(fauna()::animal)
        val zoneName = sighting.zoneId?.let { zones.get(it)?.name }
        val plantTitles = sighting.plantIds.mapNotNull { plants.get(it) }.mapNotNull { plant ->
            plant.customName ?: plant.speciesName?.let { knowledge().species(it)?.displayName ?: it }
        }
        val doc = SearchText.sighting(sighting, animal, zoneName, plantTitles)
        search.replace(SearchEntity(recordId = doc.id, kind = doc.kind.name, title = doc.title, body = doc.body))
    }

    private suspend fun index(plant: GardenPlant) {
        val kb = knowledge()
        val species = plant.speciesName?.let(kb::species)
        val zoneName = plant.zoneIds.mapNotNull { zones.get(it)?.name }.joinToString(", ").ifEmpty { null }
        val doc = SearchText.plant(plant, species, zoneName, rolesOf(plant), db.harvestDao().notes(plant.id))
        search.replace(SearchEntity(recordId = doc.id, kind = doc.kind.name, title = doc.title, body = doc.body))
    }
}

/** The text a record's meaning is worked out from: its title, then what the search index holds for it. */
internal fun meaningText(hit: SearchHit) = "${hit.title}. ${hit.body}"

private fun FloatArray.toBytes(): ByteArray {
    val buffer = ByteBuffer.allocate(size * Float.SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN)
    forEach(buffer::putFloat)
    return buffer.array()
}

private fun ByteArray.toFloats(): FloatArray {
    val buffer = ByteBuffer.wrap(this).order(ByteOrder.LITTLE_ENDIAN)
    return FloatArray(size / Float.SIZE_BYTES) { buffer.getFloat() }
}

/** What a scan found in a gallery photo. */
enum class ScanOutcome { PLANTS, NO_PLANT, FAILED }

/** A kept photo with every plant found in it, for review. */
/** How many records a plant's history holds, for the graveyard. */
data class PlantHistory(val photos: Int, val flowering: Int, val harvests: Int, val problems: Int, val care: Int)

data class PhotoReview(val photo: StoredPhoto, val takenAt: Instant, val detections: List<DetectionRecord>)

/**
 * One region of a photo, ready to store: where it is, its cut-out, whether it was in flower, the suggestions, and
 * what it seems to show.
 */
data class DetectionDraft(
    val box: BoxBp,
    val thumbnail: String,
    val flowering: Boolean,
    val candidates: List<Candidate>,
    val group: LifeGroup = LifeGroup.PLANT,
)

/** A part of a photo to add when several are added at once: a plant, or an animal or fungus as a sighting. */
sealed interface BatchAdd {
    val detectionId: String

    data class Plant(override val detectionId: String, val speciesName: String?, val customName: String?, val flowering: Boolean) : BatchAdd

    data class Sighting(override val detectionId: String, val speciesName: String?, val label: String, val group: LifeGroup) : BatchAdd
}

/** A find keeps at most this many suggestions when others are folded into it. */
private const val MAX_SUGGESTIONS = 5

/** A stored detection with its suggestions, for review. */
data class DetectionRecord(
    val id: String,
    val photoId: String,
    val box: BoxBp,
    val thumbnail: String,
    val flowering: Boolean,
    val status: DetectionStatus,
    val plantId: String?,
    val candidates: List<Candidate>,
    val takenAt: Instant,
    /** What it seems to show: a plant, or an animal or fungus to record as a sighting. */
    val group: LifeGroup = LifeGroup.PLANT,
    val sightingId: String? = null,
)

/** A day a plant was seen in flower, in a photo ([photoId]) or by the user. */
data class FloweringRecord(val id: String, val plantId: String, val day: LocalDate, val photoId: String?, val source: String) {
    val fromPhoto: Boolean get() = photoId != null

    companion object {
        const val PHOTO = "PHOTO"
        const val USER = "USER"
    }
}
