package io.github.katarem.remhome.identity.infrastructure.avatar;

import io.github.katarem.remhome.identity.application.DirectoryPhoto;
import io.github.katarem.remhome.identity.application.DirectoryPhotoReader;
import io.github.katarem.remhome.media.domain.Image;
import io.github.katarem.remhome.media.domain.ImageTooLargeException;
import io.github.katarem.remhome.media.domain.InvalidImageException;
import java.util.Hashtable;
import javax.naming.Context;
import javax.naming.NamingEnumeration;
import javax.naming.NamingException;
import javax.naming.PartialResultException;
import javax.naming.SizeLimitExceededException;
import javax.naming.directory.DirContext;
import javax.naming.directory.InitialDirContext;
import javax.naming.directory.SearchControls;
import javax.naming.directory.SearchResult;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reads user photos from an LDAP directory with JNDI: one connection per lookup (bind as the configured user, one
 * subtree search under the user base DN, close), so a restarted directory never leaves stale connections behind.
 *
 * <p>The username is never concatenated into the filter: it is passed as the {@code {0}} argument, which JNDI escapes
 * (RFC 4515). The search returns the photo attribute only, at most one entry (several matches make the lookup
 * unavailable rather than risk another user's photo), does not dereference aliases and ignores referrals. Connect and
 * read have a timeout. {@code ldaps://} uses the JVM trust store with host name verification.
 *
 * <p>Logs never contain the bind password, the username, the user DN or the filter with its argument.
 */
final class LdapDirectoryPhotoReader implements DirectoryPhotoReader {

    private static final Logger log = LoggerFactory.getLogger(LdapDirectoryPhotoReader.class);

    private final LdapProperties properties;

    LdapDirectoryPhotoReader(LdapProperties properties) {
        this.properties = properties;
    }

    @Override
    public DirectoryPhoto read(String username) {
        DirContext context = null;
        NamingEnumeration<SearchResult> results = null;
        try {
            try {
                context = new InitialDirContext(environment());
            } catch (NamingException failure) {
                // Connection and bind errors only describe the server and the configured bind DN: worth showing.
                log.warn(
                        "LDAP photo lookup failed: cannot connect or bind: {}: {}",
                        failure.getClass().getSimpleName(),
                        failure.getExplanation());
                return DirectoryPhoto.UNAVAILABLE;
            }
            results = context.search(
                    properties.userBaseDn(), properties.userFilter(), new Object[] {username}, searchControls());
            return photoOfSingleEntry(results);
        } catch (SizeLimitExceededException severalEntries) {
            log.warn("LDAP photo lookup failed: the LDAP user filter matches more than one entry");
            return DirectoryPhoto.UNAVAILABLE;
        } catch (NamingException failure) {
            // Search errors can echo the filter with the username or the user's DN: only the error type is logged.
            log.warn(
                    "LDAP photo lookup failed during the search: {}",
                    failure.getClass().getSimpleName());
            return DirectoryPhoto.UNAVAILABLE;
        } catch (RuntimeException failure) {
            // The port never throws: an unexpected JNDI failure must not reach the sign-in listener.
            log.warn("LDAP photo lookup failed: {}", failure.getClass().getSimpleName());
            return DirectoryPhoto.UNAVAILABLE;
        } finally {
            closeQuietly(results);
            closeQuietly(context);
        }
    }

    private DirectoryPhoto photoOfSingleEntry(NamingEnumeration<SearchResult> results) throws NamingException {
        if (!results.hasMore()) {
            log.debug("No directory photo: user not found");
            return DirectoryPhoto.MISSING;
        }
        var entry = results.next();
        // With a count limit of 1, a second match is reported here as a SizeLimitExceededException.
        if (hasMoreEntries(results)) {
            throw new SizeLimitExceededException("several entries match");
        }
        var attribute = entry.getAttributes().get(properties.photoAttribute());
        if (attribute == null || attribute.size() == 0) {
            log.debug("No directory photo: the entry has no photo attribute");
            return DirectoryPhoto.MISSING;
        }
        if (!(attribute.get() instanceof byte[] content)) {
            log.debug("No directory photo: the photo attribute is not binary");
            return DirectoryPhoto.MISSING;
        }
        try {
            return DirectoryPhoto.found(Image.create(content, Image.MAX_AVATAR_BYTES));
        } catch (ImageTooLargeException | InvalidImageException rejected) {
            log.debug("Directory photo of {} bytes rejected: {}", content.length, rejected.getMessage());
            return DirectoryPhoto.MISSING;
        }
    }

    /**
     * Active Directory answers a search from the domain root with referrals to other partitions; with referrals
     * ignored, JNDI reports them as a {@link PartialResultException} after the real entries, which is not a second
     * match.
     */
    private static boolean hasMoreEntries(NamingEnumeration<SearchResult> results) throws NamingException {
        try {
            return results.hasMore();
        } catch (PartialResultException onlyReferralsLeft) {
            return false;
        }
    }

    private Hashtable<String, Object> environment() {
        var timeoutMillis = String.valueOf(properties.timeout().toMillis());
        var environment = new Hashtable<String, Object>();
        environment.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.ldap.LdapCtxFactory");
        environment.put(Context.PROVIDER_URL, properties.url());
        environment.put(Context.SECURITY_AUTHENTICATION, "simple");
        environment.put(Context.SECURITY_PRINCIPAL, properties.bindDn());
        environment.put(Context.SECURITY_CREDENTIALS, properties.bindPassword());
        environment.put(Context.REFERRAL, "ignore");
        environment.put("com.sun.jndi.ldap.connect.timeout", timeoutMillis);
        environment.put("com.sun.jndi.ldap.read.timeout", timeoutMillis);
        environment.put("com.sun.jndi.ldap.connect.pool", "false");
        environment.put("java.naming.ldap.derefAliases", "never");
        // jpegPhoto is binary by default in JNDI; other photo attributes (such as thumbnailPhoto) are not.
        environment.put("java.naming.ldap.attributes.binary", properties.photoAttribute());
        return environment;
    }

    private SearchControls searchControls() {
        var controls = new SearchControls();
        controls.setSearchScope(SearchControls.SUBTREE_SCOPE);
        controls.setCountLimit(1);
        controls.setTimeLimit(Math.toIntExact(properties.timeout().toMillis()));
        controls.setReturningAttributes(new String[] {properties.photoAttribute()});
        controls.setReturningObjFlag(false);
        controls.setDerefLinkFlag(false);
        return controls;
    }

    private static void closeQuietly(@Nullable NamingEnumeration<?> results) {
        if (results == null) {
            return;
        }
        try {
            results.close();
        } catch (NamingException closeFailure) {
            log.debug(
                    "Closing the LDAP search results failed: {}",
                    closeFailure.getClass().getSimpleName());
        }
    }

    private static void closeQuietly(@Nullable DirContext context) {
        if (context == null) {
            return;
        }
        try {
            context.close();
        } catch (NamingException closeFailure) {
            log.debug(
                    "Closing the LDAP connection failed: {}",
                    closeFailure.getClass().getSimpleName());
        }
    }
}
