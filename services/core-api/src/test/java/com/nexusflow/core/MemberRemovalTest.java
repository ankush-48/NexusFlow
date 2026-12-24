package com.nexusflow.core;

import java.util.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MemberRemovalTest {
    private final JdbcTemplate db=mock(JdbcTemplate.class);
    private final Tenants tenants=mock(Tenants.class);
    private final WorkspaceController controller=new WorkspaceController(db,tenants,mock(Events.class),"mock");
    private final Sessions.User actor=new Sessions.User(UUID.randomUUID(),"Demo","demo@example.test",false);
    private final UUID org=UUID.randomUUID();

    @ParameterizedTest
    @CsvSource({"Owner,Owner,false","Admin,Owner,false","Admin,Admin,false","Owner,Member,true"})
    void ownersAndPeerAdministratorsAreProtected(String actorRole,String targetRole,boolean self) {
        UUID target=self?actor.id():UUID.randomUUID();
        when(tenants.require(org,actor)).thenReturn(actorRole);
        when(db.queryForList(anyString(),eq(org),eq(target))).thenReturn(List.of(Map.of("role",targetRole,"name","Target")));

        var denial=assertThrows(ResponseStatusException.class,()->controller.removeMember(org,target,actor));

        assertEquals(403,denial.getStatusCode().value());
        verify(db,never()).update(anyString(),any(),any());
    }
}
