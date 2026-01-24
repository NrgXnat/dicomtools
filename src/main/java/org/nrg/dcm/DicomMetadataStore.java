/*
 * DicomDB: org.nrg.dcm.DicomMetadataStore
 * XNAT http://www.xnat.org
 * Copyright (c) 2017, Washington University School of Medicine
 * All Rights Reserved
 *
 * Released under the Simplified BSD.
 */
package org.nrg.dcm;

import com.google.common.base.Function;
import com.google.common.collect.SetMultimap;
import org.dcm4che3.data.Attributes;
import org.dcm4che3.net.TransferCapability;
import org.nrg.attr.ConversionFailureException;
import org.nrg.progress.ProgressMonitorI;

import java.io.Closeable;
import java.io.IOException;
import java.net.URI;
import java.sql.SQLException;
import java.util.Collection;
import java.util.Map;
import java.util.Set;

/**
 * Storage and query interface for DICOM metadata extracted from DICOM files.
 * <p>
 * This interface provides methods for storing DICOM metadata in a queryable format,
 * typically backed by a database. It supports adding DICOM files, querying for unique
 * attribute values, finding resources matching specific criteria, and determining
 * transfer capabilities based on stored SOP classes.
 * </p>
 * <p>
 * Implementations manage the lifecycle of metadata storage, including resource cleanup
 * via the {@link Closeable} interface.
 * </p>
 *
 */
public interface DicomMetadataStore extends Closeable {
    /**
     * Adds DICOM metadata from a resource with additional columns.
     *
     * @param resource the URI of the DICOM resource
     * @param o the DICOM attributes to store
     * @param addCols additional columns to store with the metadata
     * @throws IOException if an I/O error occurs reading the resource
     * @throws SQLException if a database error occurs
     */
    void add(URI resource, Attributes o, Map<String,String> addCols) throws IOException,SQLException;

    /**
     * Adds DICOM metadata from a resource.
     *
     * @param resource the URI of the DICOM resource
     * @param o the DICOM attributes to store
     * @throws IOException if an I/O error occurs reading the resource
     * @throws SQLException if a database error occurs
     */
    void add(URI resource, Attributes o) throws IOException,SQLException;

    /**
     * Adds DICOM metadata from multiple resources with progress monitoring.
     *
     * @param resources the URIs of DICOM resources to add
     * @param addCols additional columns to store with the metadata
     * @param pm progress monitor for tracking addition progress
     * @throws IOException if an I/O error occurs reading resources
     * @throws SQLException if a database error occurs
     */
    void add(Iterable<URI> resources, Map<String,String> addCols, ProgressMonitorI pm) throws IOException,SQLException;

    /**
     * Adds DICOM metadata from multiple resources with progress monitoring.
     *
     * @param resources the URIs of DICOM resources to add
     * @param pm progress monitor for tracking addition progress
     * @throws IOException if an I/O error occurs reading resources
     * @throws SQLException if a database error occurs
     */
    void add(Iterable<URI> resources, ProgressMonitorI pm) throws IOException,SQLException;

    /**
     * Adds DICOM metadata from multiple resources with additional columns.
     *
     * @param resources the URIs of DICOM resources to add
     * @param addCols additional columns to store with the metadata
     * @throws IOException if an I/O error occurs reading resources
     * @throws SQLException if a database error occurs
     */
    void add(Iterable<URI> resources, Map<String,String> addCols) throws IOException,SQLException;

    /**
     * Adds DICOM metadata from multiple resources.
     *
     * @param resources the URIs of DICOM resources to add
     * @throws IOException if an I/O error occurs reading resources
     * @throws SQLException if a database error occurs
     */
    void add(Iterable<URI> resources) throws IOException,SQLException;

    /**
     * Adds DICOM metadata from multiple resources, applying a transformation function.
     *
     * @param resources the URIs of DICOM resources to add
     * @param fn function to transform attributes before storage
     * @throws IOException if an I/O error occurs reading resources
     * @throws SQLException if a database error occurs
     */
    void add(Iterable<URI> resources, Function<Attributes,Attributes> fn) throws IOException, SQLException;

    /**
     * Gets all resource URIs in the metadata store.
     *
     * @return set of all resource URIs
     * @throws SQLException if a database error occurs
     */
    Set<URI> getResources() throws SQLException;

    /**
     * Gets resources matching the specified attribute values.
     *
     * @param values map of attribute indices/names to required values
     * @param failed map to receive conversion failures
     * @return set of matching resource URIs
     * @throws IOException if an I/O error occurs
     * @throws SQLException if a database error occurs
     */
    Set<URI> getResourcesForValues(Map<?,String> values, Map<DicomAttributeIndex,ConversionFailureException> failed)
    throws IOException,SQLException;

    /**
     * Gets the total number of resources in the metadata store.
     *
     * @return the count of stored resources
     * @throws SQLException if a database error occurs
     */
    int getSize() throws SQLException;

    /**
     * Gets transfer capabilities for the specified role and constraints.
     *
     * @param role the transfer role (SCU or SCP)
     * @param constraints attribute constraints for filtering
     * @return array of transfer capabilities
     * @throws SQLException if a database error occurs
     */
    TransferCapability[] getTransferCapabilities(String role, Map<?,String> constraints) throws SQLException;

    /**
     * Gets transfer capabilities for the specified role and resources.
     *
     * @param role the transfer role (SCU or SCP)
     * @param resources the resources to determine capabilities for
     * @return array of transfer capabilities
     * @throws SQLException if a database error occurs
     */
    TransferCapability[] getTransferCapabilities(String role, Iterable<URI> resources) throws SQLException;

    /**
     * Gets unique combinations of the specified DICOM attributes.
     *
     * @param tags the DICOM attributes to retrieve combinations for
     * @param failed map to receive conversion failures
     * @return set of unique attribute value combinations
     * @throws IOException if an I/O error occurs
     * @throws SQLException if a database error occurs
     */
    Set<Map<DicomAttributeIndex,String>> getUniqueCombinations(Collection<DicomAttributeIndex> tags,
            Map<DicomAttributeIndex,ConversionFailureException> failed)
            throws IOException,SQLException;

    /**
     * Gets unique combinations of requested attributes given fixed values for others.
     *
     * @param given map of fixed attribute values to constrain results
     * @param requested attributes to retrieve unique combinations for
     * @param failed map to receive conversion failures
     * @return set of unique attribute value combinations matching constraints
     * @throws IOException if an I/O error occurs
     * @throws SQLException if a database error occurs
     */
    Set<Map<DicomAttributeIndex,String>> getUniqueCombinationsGivenValues(
            Map<?,? extends String> given, Collection<? extends DicomAttributeIndex> requested,
            Map<? extends DicomAttributeIndex,ConversionFailureException> failed)
            throws IOException,SQLException;

    /**
     * Gets all unique values for a single DICOM attribute.
     *
     * @param index the DICOM attribute to query
     * @return set of unique values for the attribute
     * @throws ConversionFailureException if attribute conversion fails
     * @throws IOException if an I/O error occurs
     * @throws SQLException if a database error occurs
     */
    Set<String> getUniqueValues(DicomAttributeIndex index)
    throws ConversionFailureException,IOException,SQLException;

    /**
     * Gets unique values for multiple DICOM attributes.
     *
     * @param tags the DICOM attributes to query
     * @param failed map to receive conversion failures
     * @return multimap of attributes to their unique values
     * @throws IOException if an I/O error occurs
     * @throws SQLException if a database error occurs
     */
    SetMultimap<DicomAttributeIndex,String> getUniqueValues(Collection<DicomAttributeIndex> tags,
            Map<DicomAttributeIndex,ConversionFailureException> failed)
            throws IOException,SQLException;

    /**
     * Gets unique values for requested attributes given fixed values for others.
     *
     * @param given map of fixed attribute values to constrain results
     * @param requested attributes to retrieve unique values for
     * @param failed map to receive conversion failures
     * @return multimap of requested attributes to their unique values
     * @throws IOException if an I/O error occurs
     * @throws SQLException if a database error occurs
     */
    SetMultimap<DicomAttributeIndex,String> getUniqueValuesGiven(Map<?,String> given,
            Collection<DicomAttributeIndex> requested, Map<DicomAttributeIndex,ConversionFailureException> failed)
            throws IOException,SQLException;

    /**
     * Gets attribute values for resources matching the specified constraints.
     *
     * @param tags the attributes to retrieve values for
     * @param constraints attribute constraints for filtering resources
     * @return map of resource URIs to their attribute values
     * @throws SQLException if a database error occurs
     */
    Map<URI,Map<DicomAttributeIndex,String>> getValuesForResourcesMatching(Collection<DicomAttributeIndex> tags,
            Map<?,String> constraints) throws SQLException;

    /**
     * Removes the specified resources from the metadata store.
     *
     * @param resources the resource URIs to remove
     * @throws SQLException if a database error occurs
     */
    void remove(Iterable<URI> resources) throws SQLException;

    /**
     * Removes resources matching the specified attribute constraints.
     *
     * @param constraints attribute constraints for selecting resources to remove
     * @throws SQLException if a database error occurs
     */
    void remove(Map<?,String> constraints) throws SQLException;
}
