/*
 * dicomtools: org.nrg.dcm.DicomSender
 * XNAT http://www.xnat.org
 * Copyright (c) 2017, Washington University School of Medicine
 * All Rights Reserved
 *
 * Released under the Simplified BSD.
 */

package org.nrg.dcm;

import org.dcm4che3.data.Attributes;
import org.dcm4che3.data.Tag;
import org.dcm4che3.data.UID;
import org.dcm4che3.net.ApplicationEntity;
import org.dcm4che3.net.Association;
import org.dcm4che3.net.Connection;
import org.dcm4che3.net.DataWriterAdapter;
import org.dcm4che3.net.Device;
import org.dcm4che3.net.DimseRSP;
import org.dcm4che3.net.IncompatibleConnectionException;
import org.dcm4che3.net.TransferCapability;
import org.dcm4che3.net.pdu.AAssociateRQ;
import org.nrg.dicom.mizer.objects.DicomObjectI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.net.ssl.SSLContext;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URISyntaxException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;

import static org.nrg.dcm.DimseRSPStatusHandler.ServiceStatus;

/**
 * @author Kevin A. Archie &lt;karchie@wustl.edu&gt;
 *         Minimal DICOM Storage Service SCU
 */
public class DicomSenderOld {
    // these three arrays lifted from DcmSnd
    private static final String[] IVLE_TS = {
            UID.ImplicitVRLittleEndian,
            UID.ExplicitVRLittleEndian,
            UID.ExplicitVRBigEndian,
            };

    private static final String[] EVLE_TS = {
            UID.ExplicitVRLittleEndian,
            UID.ImplicitVRLittleEndian,
            UID.ExplicitVRBigEndian,
            };

    private static final String[] EVBE_TS = {
            UID.ExplicitVRBigEndian,
            UID.ExplicitVRLittleEndian,
            UID.ImplicitVRLittleEndian,
            };

    private static final String DEVICE_NAME          = "DicomSender";
    private static final String THREAD_EXECUTOR_NAME = "DicomSender";


    private final Logger logger = LoggerFactory.getLogger(DicomSenderOld.class);

    private       Association assoc;
    private final String[]    tsuids;

    private final int priority = 0;

    private final ApplicationEntity localAE, remoteAE;
    private final Device device;

    public DicomSenderOld(final ApplicationEntity localAE, final ApplicationEntity remoteAE) {
        this.localAE = localAE;
        this.remoteAE = remoteAE;

        device = new Device(DEVICE_NAME);
        device.addApplicationEntity(this.localAE);
        device.addConnection(localAE.getConnections().get(0));

        final Collection<String> tsuids = new HashSet<>();
        for (final TransferCapability tc : localAE.getTransferCapabilities()) {
            if (tc.getRole() == TransferCapability.Role.SCU) {
                tsuids.addAll(Arrays.asList(tc.getTransferSyntaxes()));
            }
        }
        this.tsuids = tsuids.toArray(new String[0]);

        assoc = null;
    }

    /**
     * Initialize a TLS connection with the given security information
     *
     * @param keyStoreURL    Location of keystore
     * @param keyStorePass   Password for keystore
     * @param keyPass        Password for key
     * @param trustStoreURL  Location of trust store
     * @param trustStorePass Password for trust store
     * @throws IOException              When an error occurs reading or writing data.
     * @throws GeneralSecurityException When a security error occurs.
     */
    public void initTLS(final String keyStoreURL, final String keyStorePass, final String keyPass,
                        final String trustStoreURL, final String trustStorePass) throws IOException, GeneralSecurityException {
        Connection conn = this.localAE.getConnections().get(0);
        System.setProperty("javax.net.ssl.keyStore", keyStoreURL);
        System.setProperty("javax.net.ssl.keyStorePassword", keyStorePass);
        System.setProperty("javax.net.ssl.trustStore", trustStoreURL);
        System.setProperty("javax.net.ssl.trustStorePassword", trustStorePass);

        System.setProperty("javax.net.ssl.keyStoreType", "JKS");
        System.setProperty("javax.net.ssl.trustStoreType", "JKS");

        conn.setTlsProtocols("TLSv1.2", "TLSv1.3");
        conn.setTlsCipherSuites(
                "TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256",
                "TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384"
        );
    }

    public void setSSLContext(final SSLContext context) {
        Connection conn = this.localAE.getConnections().get(0);
        conn.setTlsProtocols("TLSv1.2", "TLSv1.3");
        conn.setTlsCipherSuites(context.getSupportedSSLParameters().getCipherSuites());
    }

    public String send(DicomObjectI doj, String tsuid) {
        try {
            return send(doj.getAttributes(), tsuid);
        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (CStoreException e) {
            throw new RuntimeException(e);
        }
    }

    public String send(final Attributes o, String tsuid)
            throws IOException, CStoreException {
        if (null == assoc || !assoc.isReadyForDataTransfer()) {
            try {
                assoc = connect();
            } catch (InterruptedException e) {
                logger.error("unable to (re)open association", e);
                throw new IOException("thread interrupted opening association: " + e.getMessage());
            } catch (IncompatibleConnectionException e) {
                throw new RuntimeException(e);
            } catch (GeneralSecurityException e) {
                throw new RuntimeException(e);
            }
        }

        // TODO: error checking
        final String cuid = o.getString(Tag.SOPClassUID);
        final String iuid = o.getString(Tag.SOPInstanceUID);

        // TODO: select transfer syntax
        tsuid = selectTransferSyntax(tsuids, tsuid);

        final CStoreRSPHandler rsph = new CStoreRSPHandler(assoc.nextMessageID());

        try {
            DimseRSP rsp = assoc.cstore(cuid, iuid, priority, new DataWriterAdapter(o), tsuid);
            rsp.next();
        } catch (Exception e) {
            logger.error("send failed", e);
            throw new IOException("C-STORE failed: " + e.getMessage());
        }

        final ServiceStatus status = rsph.getStatus();
        if (ServiceStatus.SUCCESS == status) {
            return null;
        } else if (ServiceStatus.WARNING == status) {
            return rsph.toString();
        } else if (ServiceStatus.FAILURE == status) {
            throw new CStoreException(rsph.toString());
        } else {
            throw new RuntimeException("Undefined ServiceStatus " + status);
        }
    }


    public void close() {
        try {
            if (null != assoc) {
                assoc.release();
            }
        } catch (IOException e) {
            logger.warn("release interrupted", e);
        }
    }

    public void abort() {
        assoc.abort();
    }

    private static InputStream openURI(final URI uri) throws IOException {
        final String scheme = uri.getScheme();
        if (null == scheme || "file".equals(scheme)) {
            return new FileInputStream(uri.getPath());
        } else if ("resource".equalsIgnoreCase(scheme)) {
            return DicomSenderOld.class.getClassLoader().getResourceAsStream(uri.getPath());
        }
        try {
            return uri.toURL().openStream();
        } catch (MalformedURLException e) {
            // last-ditch attempt
            return new FileInputStream(uri.getPath());
        }
    }

    private static String toKeyStoreType(final String fname) {
        return null == fname ? null : fname.matches(".*\\.[pP]12\\Z") ? "PKCS12" : "JKS";
    }

    private static KeyStore loadKeyStore(final String uri, final char[] password)
            throws IOException, GeneralSecurityException {
        if (null == uri) {
            return null;
        }

        final KeyStore    key = KeyStore.getInstance(toKeyStoreType(uri));
        final InputStream is;
        try {
            is = openURI(new URI(uri));
        } catch (URISyntaxException e) {
            throw new FileNotFoundException("invalid keystore URI " + e.getMessage());
        }
        try {
            key.load(is, password);
            return key;
        } finally {
            is.close();
        }
    }

    /**
     * Lifted from DcmSnd
     *
     * @param available The available transfer syntaxes.
     * @param tsuid     The specified transfer syntax ID.
     * @return The specified transfer syntax.
     */
    private String selectTransferSyntax(String[] available, String tsuid) {
        if (UID.ImplicitVRLittleEndian.equals(tsuid)) {
            return selectTransferSyntax(available, IVLE_TS);
        }
        if (UID.ExplicitVRLittleEndian.equals(tsuid)) {
            return selectTransferSyntax(available, EVLE_TS);
        }
        if (UID.ExplicitVRBigEndian.equals(tsuid)) {
            return selectTransferSyntax(available, EVBE_TS);
        }
        return tsuid;
    }

    /**
     * Lifted from DcmSnd
     *
     * @param available The available transfer syntaxes.
     * @param tsuids    The specified transfer syntax IDs.
     * @return The first transfer syntax found matching one of the IDs.
     */
    private String selectTransferSyntax(final String[] available, final String[] tsuids) {
        for (final String tsuid : tsuids) {
            for (final String anAvailable : available) {
                if (anAvailable.equals(tsuid)) {
                    return anAvailable;
                }
            }
        }
        return null;
    }

    private Association connect() throws IOException, InterruptedException, IncompatibleConnectionException, GeneralSecurityException {
        AAssociateRQ rq = new AAssociateRQ();
        rq.setCalledAET(remoteAE.getAETitle());
        rq.setCallingAET(localAE.getAETitle());

        return localAE.connect(remoteAE.getConnections().get(0), rq);
    }
}
