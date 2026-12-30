package tn.esprit.greencity.resources.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import tn.esprit.greencity.resources.entity.ResourceMaintenance;

public interface MaintenanceRepository extends JpaRepository<ResourceMaintenance, Long> {

    @Query("""
            select m from ResourceMaintenance m
            where m.resourceType = tn.esprit.greencity.resources.entity.ResourceType.VEHICLE
                and m.resourceId in (select v.id from Vehicle v where v.cityId = :cityId)
              or m.resourceType = tn.esprit.greencity.resources.entity.ResourceType.EQUIPMENT
                and m.resourceId in (select e.id from Equipment e where e.cityId = :cityId)
            order by m.maintenanceDate desc, m.id desc""")
    List<ResourceMaintenance> findByCity(Long cityId);
}
