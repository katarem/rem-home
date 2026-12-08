package io.github.katarem.remhome.support;

import com.unboundid.ldap.listener.InMemoryDirectoryServer;
import com.unboundid.ldap.listener.InMemoryDirectoryServerConfig;
import com.unboundid.ldap.listener.InMemoryDirectoryServerSnapshot;
import com.unboundid.ldap.listener.InMemoryListenerConfig;
import com.unboundid.ldap.listener.SelfSignedCertificateGenerator;
import com.unboundid.ldap.listener.interceptor.InMemoryInterceptedSearchRequest;
import com.unboundid.ldap.listener.interceptor.InMemoryInterceptedSimpleBindRequest;
import com.unboundid.ldap.listener.interceptor.InMemoryOperationInterceptor;
import com.unboundid.ldap.sdk.Attribute;
import com.unboundid.ldap.sdk.DN;
import com.unboundid.ldap.sdk.Entry;
import com.unboundid.ldap.sdk.LDAPException;
import com.unboundid.ldap.sdk.Modification;
import com.unboundid.ldap.sdk.ModificationType;
import com.unboundid.ldap.sdk.RDN;
import com.unboundid.util.ssl.KeyStoreKeyManager;
import com.unboundid.util.ssl.SSLUtil;
import com.unboundid.util.ssl.TrustAllTrustManager;
import java.net.InetAddress;
import java.time.Duration;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;

/**
 * LDAP directory simulated in memory with the UnboundID LDAP SDK, laid out like LLDAP: base {@value #BASE_DN}, users
 * under {@value #USERS_DN} (plus {@value #OTHER_DN} outside the user base DN), a read-only bind user and two users,
 * {@code alice} with a {@code jpegPhoto} ({@link TestImages#JPEG}) and {@code bob} without one. Listens on
 * {@code 127.0.0.1} with plain LDAP and with LDAPS (a self-signed certificate no JVM trusts). One instance is shared by
 * every test of the JVM: call {@link #reset()} before each test.
 */
public final class LdapServerMock {

    public static final String BASE_DN = "dc=example,dc=com";
    public static final String USERS_DN = "ou=people," + BASE_DN;
    public static final String OTHER_DN = "ou=other," + BASE_DN;
    public static final String BIND_DN = "uid=rem-home," + USERS_DN;
    public static final String BIND_PASSWORD = "test-bind-password";

    private static final String LDAP_LISTENER = "LDAP";
    private static final String LDAPS_LISTENER = "LDAPS";

    private static LdapServerMock instance;

    private final InMemoryDirectoryServer server;
    private final InMemoryDirectoryServerSnapshot initialState;
    private final AtomicInteger simpleBinds = new AtomicInteger();
    private volatile Duration searchDelay = Duration.ZERO;

    private LdapServerMock() {
        try {
            var config = new InMemoryDirectoryServerConfig(BASE_DN);
            config.setListenerConfigs(
                    InMemoryListenerConfig.createLDAPConfig(LDAP_LISTENER, InetAddress.getLoopbackAddress(), 0, null),
                    InMemoryListenerConfig.createLDAPSConfig(
                            LDAPS_LISTENER, InetAddress.getLoopbackAddress(), 0, selfSignedServerSockets(), null));
            config.addInMemoryOperationInterceptor(new Interceptor());
            server = new InMemoryDirectoryServer(config);
            server.add(
                    new Entry(BASE_DN, new Attribute("objectClass", "top", "domain"), new Attribute("dc", "example")));
            server.add(organizationalUnit(USERS_DN, "people"));
            server.add(organizationalUnit(OTHER_DN, "other"));
            server.add(user(BIND_DN, "rem-home", null, BIND_PASSWORD));
            addUser(USERS_DN, "alice", TestImages.JPEG);
            addUser(USERS_DN, "bob", null);
            initialState = server.createSnapshot();
            server.startListening();
        } catch (Exception startFailure) {
            throw new IllegalStateException("Cannot start the in-memory LDAP server", startFailure);
        }
    }

    public static synchronized LdapServerMock instance() {
        if (instance == null) {
            instance = new LdapServerMock();
        }
        return instance;
    }

    /** {@code ldap://127.0.0.1:<port>}. */
    public String url() {
        return "ldap://127.0.0.1:" + server.getListenPort(LDAP_LISTENER);
    }

    /** {@code ldaps://127.0.0.1:<port>}, served with a self-signed certificate. */
    public String ldapsUrl() {
        return "ldaps://127.0.0.1:" + server.getListenPort(LDAPS_LISTENER);
    }

    /** Restores the initial entries, removes the search delay and resets the bind counter. */
    public void reset() {
        server.restoreSnapshot(initialState);
        searchDelay = Duration.ZERO;
        simpleBinds.set(0);
    }

    /** Adds an {@code inetOrgPerson} {@code uid=<uid>} under {@code parentDn}, with {@code photo} as jpegPhoto. */
    public void addUser(String parentDn, String uid, byte @Nullable [] photo) {
        try {
            server.add(user(userDn(parentDn, uid), uid, photo, null));
        } catch (LDAPException failure) {
            throw new IllegalStateException("Cannot add the test user", failure);
        }
    }

    /** Replaces the jpegPhoto of {@code uid} (under {@link #USERS_DN}) with {@code photo}, any bytes allowed. */
    public void setPhoto(String uid, byte[] photo) {
        modify(userDn(USERS_DN, uid), new Modification(ModificationType.REPLACE, "jpegPhoto", photo));
    }

    public void removePhoto(String uid) {
        modify(userDn(USERS_DN, uid), new Modification(ModificationType.DELETE, "jpegPhoto"));
    }

    /** Changes the password of the bind user, so binds with {@link #BIND_PASSWORD} fail. */
    public void setBindPassword(String password) {
        modify(BIND_DN, new Modification(ModificationType.REPLACE, "userPassword", password));
    }

    /** Delays every search request by {@code delay} before it is processed. */
    public void delaySearches(Duration delay) {
        searchDelay = delay;
    }

    /** Simple bind requests received since the last {@link #reset()}. */
    public int simpleBinds() {
        return simpleBinds.get();
    }

    private void modify(String dn, Modification modification) {
        try {
            server.modify(dn, modification);
        } catch (LDAPException failure) {
            throw new IllegalStateException("Cannot modify the test entry", failure);
        }
    }

    /** The DN of {@code uid} under {@code parentDn}, with the value escaped (uids may contain special characters). */
    private static String userDn(String parentDn, String uid) {
        try {
            return new DN(new RDN("uid", uid), new DN(parentDn)).toString();
        } catch (LDAPException invalidDn) {
            throw new IllegalArgumentException("Invalid test DN", invalidDn);
        }
    }

    private static Entry organizationalUnit(String dn, String name) {
        return new Entry(dn, new Attribute("objectClass", "top", "organizationalUnit"), new Attribute("ou", name));
    }

    private static Entry user(String dn, String uid, byte @Nullable [] photo, @Nullable String password) {
        var attributes = new ArrayList<Attribute>();
        attributes.add(new Attribute("objectClass", "top", "person", "organizationalPerson", "inetOrgPerson"));
        attributes.add(new Attribute("uid", uid));
        attributes.add(new Attribute("cn", uid));
        attributes.add(new Attribute("sn", uid));
        if (photo != null) {
            attributes.add(new Attribute("jpegPhoto", photo));
        }
        if (password != null) {
            attributes.add(new Attribute("userPassword", password));
        }
        return new Entry(dn, attributes);
    }

    private static javax.net.ssl.SSLServerSocketFactory selfSignedServerSockets() throws Exception {
        var keyStore = SelfSignedCertificateGenerator.generateTemporarySelfSignedCertificate("rem-home-test", "PKCS12");
        var keyManager = new KeyStoreKeyManager(keyStore.getFirst(), keyStore.getSecond(), "PKCS12", null);
        return new SSLUtil(keyManager, new TrustAllTrustManager()).createSSLServerSocketFactory();
    }

    private final class Interceptor extends InMemoryOperationInterceptor {

        @Override
        public void processSimpleBindRequest(InMemoryInterceptedSimpleBindRequest request) {
            simpleBinds.incrementAndGet();
        }

        @Override
        public void processSearchRequest(InMemoryInterceptedSearchRequest request) {
            var delay = searchDelay;
            if (delay.isZero()) {
                return;
            }
            try {
                // Simulates a slow directory: the server thread of this connection holds the response.
                Thread.sleep(delay);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
