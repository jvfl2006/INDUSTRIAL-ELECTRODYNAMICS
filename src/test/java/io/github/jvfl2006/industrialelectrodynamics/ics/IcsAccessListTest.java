package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IcsAccessListTest {
    private static final UUID owner=UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID engineer=UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final UUID operator=UUID.fromString("00000000-0000-4000-8000-000000000003");
    private static final UUID viewer=UUID.fromString("00000000-0000-4000-8000-000000000004");

    @Test void newPanelOwnerCanManageAndDelegateRoleOnlyOnce() {
        var a=new IcsAccessList();
        a.claim(owner);
        assertTrue(a.manages(owner,false));
        assertTrue(a.canOperate(owner,false));
        assertFalse(a.canEdit(engineer,false));
        assertFalse(a.canOperate(operator,false));
        assertThrows(IllegalStateException.class,()->a.claim(operator));
    }
    @Test void independentEngineerAndOperatorPrivileges() {
        var a=new IcsAccessList();
        a.claim(owner);
        a.grant(engineer,IcsAccessList.Role.ENGINEER);
        a.grant(operator,IcsAccessList.Role.OPERATOR);
        a.grant(viewer,IcsAccessList.Role.VIEWER);
        assertTrue(a.canEdit(engineer,false));
        assertFalse(a.canOperate(engineer,false));
        assertTrue(a.canEdit(operator,false));
        assertTrue(a.canOperate(operator,false));
        assertFalse(a.canEdit(viewer,false));
        assertFalse(a.canOperate(viewer,false));
        assertFalse(a.manages(operator,false));
        assertTrue(a.manages(viewer,true));
        a.revoke(operator);
        assertFalse(a.canOperate(operator,false));
    }
    @Test void oldWorldWithoutOwnerPreservesEditingButNotControl() {
        var a=new IcsAccessList();
        assertTrue(a.canEdit(engineer,false));
        assertFalse(a.canOperate(engineer,false));
        assertTrue(a.canOperate(engineer,true));
        assertFalse(a.manages(engineer,false));
    }
    @Test void boundedOwnerSafePersistenceRejectsBadRecords() {
        var a=new IcsAccessList();
        a.claim(owner);
        for(int i=0;i<IcsAccessList.MAX_DELEGATES;i++)
            a.grant(new UUID(123,200+i),IcsAccessList.Role.VIEWER);
        assertEquals(16,a.delegates().size());
        assertThrows(IllegalArgumentException.class,()->a.grant(engineer,IcsAccessList.Role.OPERATOR));
        assertThrows(IllegalArgumentException.class,()->a.revoke(owner));
        assertThrows(IllegalArgumentException.class,()->a.grant(owner,IcsAccessList.Role.OPERATOR));
        var b=new IcsAccessList();
        b.restore(owner,a.delegates());
        assertEquals(a.delegates(),b.delegates());
        assertEquals(owner,b.owner());
        assertThrows(IllegalArgumentException.class,
                ()->b.restore(owner,Map.of(owner,IcsAccessList.Role.VIEWER)));
        assertEquals(a.delegates(),b.delegates());
    }
}
