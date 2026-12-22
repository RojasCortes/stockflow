package com.stockflow.categories;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    @Query("select c from Category c order by lower(c.name)")
    List<Category> findAllByName();

    @Query("select count(c) > 0 from Category c where lower(c.name) = lower(:name)")
    boolean existsByName(String name);
}
