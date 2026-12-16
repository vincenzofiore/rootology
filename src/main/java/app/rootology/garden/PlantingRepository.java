package app.rootology.garden;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

interface PlantingRepository extends JpaRepository<Planting, Long> {

	List<Planting> findByPlotIdOrderByPlantedOnDesc(Long plotId);

	List<Planting> findByPlotGardenSpaceIdOrderByPlantedOnDesc(Long spaceId);

	/**
	 * Every planting with its area and garden in one query: read lazily, an area deleted
	 * in the meantime would fail the caller for every garden (#201).
	 */
	@Query("select p from Planting p join fetch p.plot plot join fetch plot.garden")
	List<Planting> findAllWithPlotAndGarden();

}
