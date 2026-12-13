package com.fasterxml.jackson.databind.views;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.annotation.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;
import com.fasterxml.jackson.databind.testutil.DatabindTestUtil;

import static org.junit.jupiter.api.Assertions.*;

// [databind#5969] / [databind#5971]: `@JsonView` must also be honored by the
// property-based-creator path used when the POJO has `@JsonUnwrapped` properties
// (`deserializeUsingPropertyBasedWithUnwrapped()`): both for creator parameters
// (#5971) and for regular properties buffered before the creator is complete
// (#5969). Covers regular bean and builder-based variants.
public class UnwrappedCreatorViewBypass5969And5971Test extends DatabindTestUtil
{
    static class PublicV { }
    static class AdminV extends PublicV { }

    static class Location {
        public int x, y;
    }

    // Regular POJO: 3-arg property-based creator (last one admin-only),
    // an unwrapped property and an admin-only setter.
    static class Bean {
        public final String name, city, role;
        protected String password;

        @JsonUnwrapped
        public Location location;

        @JsonCreator
        public Bean(@JsonProperty("name") String n,
                @JsonProperty("city") String c,
                @JsonProperty("role") @JsonView(AdminV.class) String r) {
            name = n; city = c; role = r;
        }

        @JsonView(AdminV.class)
        public void setPassword(String p) { password = p; }
    }

    // Builder-based variant of the above
    @JsonDeserialize(builder = Account.Builder.class)
    static class Account {
        public final String name, city, role, password;
        public final Location location;

        Account(Builder b) {
            name = b.name; city = b.city; role = b.role;
            password = b.password; location = b.location;
        }

        @JsonPOJOBuilder(withPrefix = "")
        static class Builder {
            String name, city, role, password;
            Location location;

            @JsonCreator
            public Builder(@JsonProperty("name") String n,
                    @JsonProperty("city") String c,
                    @JsonProperty("role") @JsonView(AdminV.class) String r) {
                name = n; city = c; role = r;
            }

            @JsonView(AdminV.class)
            public Builder password(String p) { password = p; return this; }

            @JsonUnwrapped
            public Builder location(Location l) { location = l; return this; }

            public Account build() { return new Account(this); }
        }
    }

    private final ObjectMapper MAPPER = newJsonMapper();

    /*
    /**********************************************************************
    /* Regular bean
    /**********************************************************************
     */

    // [databind#5971]
    @Test
    public void beanCreatorPropViewHonoredWithUnwrapped() throws Exception {
        String json = a2q("{'name':'alice','role':'ADMIN','x':1,'y':2,'city':'NY'}");
        Bean b = MAPPER.readerFor(Bean.class).withView(PublicV.class).readValue(json);
        assertEquals("alice", b.name);
        assertEquals("NY", b.city);
        assertNotNull(b.location);
        assertEquals(1, b.location.x);
        assertEquals(2, b.location.y);
        assertNull(b.role, "creator property 'role' should be hidden by active view");
    }

    // [databind#5969]
    @Test
    public void beanRegularPropViewHonoredWithUnwrapped() throws Exception {
        String json = a2q("{'name':'alice','password':'BYPASS','x':1,'y':2,'city':'NY'}");
        Bean b = MAPPER.readerFor(Bean.class).withView(PublicV.class).readValue(json);
        assertEquals("alice", b.name);
        assertEquals("NY", b.city);
        assertNotNull(b.location);
        assertEquals(1, b.location.x);
        assertNull(b.password, "password should be hidden by active view");
    }

    @Test
    public void beanAdminViewStillWritesWithUnwrapped() throws Exception {
        String json = a2q("{'name':'alice','password':'OK','x':1,'y':2,'city':'NY','role':'ADMIN'}");
        Bean b = MAPPER.readerFor(Bean.class).withView(AdminV.class).readValue(json);
        assertEquals("alice", b.name);
        assertEquals("NY", b.city);
        assertEquals("ADMIN", b.role);
        assertEquals("OK", b.password);
        assertNotNull(b.location);
        assertEquals(2, b.location.y);
    }

    /*
    /**********************************************************************
    /* Builder-based
    /**********************************************************************
     */

    // [databind#5971]
    @Test
    public void builderCreatorPropViewHonoredWithUnwrapped() throws Exception {
        String json = a2q("{'name':'alice','role':'ADMIN','x':1,'y':2,'city':'NY'}");
        Account a = MAPPER.readerFor(Account.class).withView(PublicV.class).readValue(json);
        assertEquals("alice", a.name);
        assertEquals("NY", a.city);
        assertNotNull(a.location);
        assertEquals(1, a.location.x);
        assertEquals(2, a.location.y);
        assertNull(a.role, "creator property 'role' should be hidden by active view");
    }

    // [databind#5969]
    @Test
    public void builderRegularPropViewHonoredWithUnwrapped() throws Exception {
        String json = a2q("{'name':'alice','password':'BYPASS','x':1,'y':2,'city':'NY'}");
        Account a = MAPPER.readerFor(Account.class).withView(PublicV.class).readValue(json);
        assertEquals("alice", a.name);
        assertEquals("NY", a.city);
        assertNotNull(a.location);
        assertEquals(1, a.location.x);
        assertNull(a.password, "password should be hidden by active view");
    }

    @Test
    public void builderAdminViewStillWritesWithUnwrapped() throws Exception {
        String json = a2q("{'name':'alice','password':'OK','x':1,'y':2,'city':'NY','role':'ADMIN'}");
        Account a = MAPPER.readerFor(Account.class).withView(AdminV.class).readValue(json);
        assertEquals("alice", a.name);
        assertEquals("NY", a.city);
        assertEquals("ADMIN", a.role);
        assertEquals("OK", a.password);
        assertNotNull(a.location);
        assertEquals(2, a.location.y);
    }
}
