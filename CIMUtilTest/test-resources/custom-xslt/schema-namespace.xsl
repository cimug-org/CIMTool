<?xml version="1.0" encoding="UTF-8"?>
<!-- A custom stylesheet that writes the schema namespace it is given as a
     parameter, and the one on the root element of the profile XML
     (issue #377). -->
<xsl:stylesheet version="3.0" xmlns:xsl="http://www.w3.org/1999/XSL/Transform">
	<xsl:param name="schemaNamespace"/>
	<xsl:output method="text"/>
	<xsl:template match="/">
		<xsl:value-of select="$schemaNamespace, /*/@schemaNamespace"/>
	</xsl:template>
</xsl:stylesheet>
