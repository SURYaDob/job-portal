package com.jobportal.repository;

import com.jobportal.model.EmploymentType;
import com.jobportal.model.Job;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface JobRepository extends JpaRepository<Job, Long> {

    @Query("""
            select j from Job j
            where j.active = true
              and (:keyword = '' or lower(j.title) like lower(concat('%', :keyword, '%'))
                   or lower(j.company) like lower(concat('%', :keyword, '%'))
                   or lower(j.skills) like lower(concat('%', :keyword, '%')))
              and (:location = '' or lower(j.location) like lower(concat('%', :location, '%')))
              and (:type is null or j.employmentType = :type)
            """)
    Page<Job> search(@Param("keyword") String keyword,
                     @Param("location") String location,
                     @Param("type") EmploymentType type,
                     Pageable pageable);

    List<Job> findByRecruiterIdOrderByCreatedAtDesc(Long recruiterId);
}
