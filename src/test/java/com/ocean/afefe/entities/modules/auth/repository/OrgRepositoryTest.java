package com.ocean.afefe.entities.modules.auth.repository;

import com.ocean.afefe.entities.modules.auth.models.Organization;
import com.ocean.afefe.entities.modules.auth.models.OrganizationRole;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.query.parser.PartTree;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

class OrgRepositoryTest {

    @Test
    void findFirstByRoleOrderByCreatedAtAscIdAscReturnsOneRowOldestFirst() {
        PartTree tree = new PartTree("findFirstByRoleOrderByCreatedAtAscIdAsc", Organization.class);

        assertThat(tree.isLimiting()).isTrue();
        assertThat(tree.getMaxResults()).isEqualTo(1);
        assertThat(tree.getParts()).extracting(part -> part.getProperty().getSegment()).containsExactly("role");
        assertThat(tree.getSort()).containsExactly(Sort.Order.asc("createdAt"), Sort.Order.asc("id"));
    }

    @Test
    void findFirstByRoleDelegatesToTheOrderedQuery() {
        OrgRepository repository = mock(OrgRepository.class, CALLS_REAL_METHODS);
        Organization oldest = new Organization();
        doReturn(oldest).when(repository).findFirstByRoleOrderByCreatedAtAscIdAsc(OrganizationRole.OWNER);

        assertThat(repository.findFirstByRole(OrganizationRole.OWNER)).isSameAs(oldest);
    }
}
