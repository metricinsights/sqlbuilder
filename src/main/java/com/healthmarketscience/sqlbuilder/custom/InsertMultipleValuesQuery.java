package com.healthmarketscience.sqlbuilder.custom;

import com.healthmarketscience.common.util.AppendableExt;
import com.healthmarketscience.sqlbuilder.Converter;
import com.healthmarketscience.sqlbuilder.InsertQuery;
import com.healthmarketscience.sqlbuilder.SqlContext;
import com.healthmarketscience.sqlbuilder.SqlObject;
import com.healthmarketscience.sqlbuilder.SqlObjectList;
import com.healthmarketscience.sqlbuilder.ValidationContext;
import com.healthmarketscience.sqlbuilder.ValidationException;
import com.healthmarketscience.sqlbuilder.ValueObject;
import com.healthmarketscience.sqlbuilder.dbspec.Column;
import com.healthmarketscience.sqlbuilder.dbspec.Table;
import com.healthmarketscience.sqlbuilder.dbspec.basic.DbColumn;
import org.apache.commons.lang3.StringUtils;

import java.io.IOException;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.List;

public class InsertMultipleValuesQuery extends InsertQuery {
    private SqlObjectList<SqlObjectList<SqlObject>> queryValues;
    protected Converter<Object, SqlObject> valueToObjectConverter;
    protected DateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
    private boolean needEscapeQuotes;

    public InsertMultipleValuesQuery(Table table) {
        super(table);
        valueToObjectConverter = new Converter<>() {
            @Override
            public SqlObject convert(Object src) {
                if (src instanceof Date) {
                    return new ValueObject(dateFormat.format(src));
                }

                if (src instanceof String) {
                    return new ValueObject(validateInput(String.valueOf(src)));
                }

                return toValueSqlObject(src);
            }
        };
    }

    protected String validateInput(String input) {
        if (input == null) {
            return null;
        }
        return StringUtils.replace(input, "'", "''");
    }

    public InsertMultipleValuesQuery addColumns(Collection<DbColumn> columns, List<List<Object>> values) {
        queryValues = SqlObjectList.create();
        _columns = SqlObjectList.create();

        _columns.addObjects(Converter.CUSTOM_COLUMN_TO_OBJ, columns.toArray());

        for (List<Object> row : values) {
            SqlObjectList<SqlObject> rowOfValues = SqlObjectList.create();
            rowOfValues.addObjects(valueToObjectConverter, row.toArray());
            queryValues.addObject(rowOfValues);
        }

        return this;
    }

    public InsertMultipleValuesQuery addPreparedColumns(Collection<? extends Column> columns) {
        queryValues = SqlObjectList.create();
        _columns = SqlObjectList.create();

        _columns.addObjects(Converter.CUSTOM_COLUMN_TO_OBJ, columns.toArray());

        SqlObjectList<SqlObject> rowOfValues = SqlObjectList.create();
        rowOfValues.addObjects(valueToObjectConverter, Collections.nCopies(columns.size(), QUESTION_MARK));
        queryValues.addObject(rowOfValues);

        return this;
    }

    @Override
    protected void appendTo(AppendableExt app, SqlContext newContext) throws IOException {
        newContext.setUseTableAliases(false);

        appendPrefixTo(app);

        // Values are written straight to the output: rendering each one to its own String first
        // dominates the allocations of a large multi-row insert.
        app.append("VALUES ");
        String rowDelimiter = "";
        for (SqlObjectList<SqlObject> row : queryValues) {
            app.append(rowDelimiter).append("(");
            String valueDelimiter = "";
            for (SqlObject value : row) {
                app.append(valueDelimiter);
                // a value must not see the context of this insert, otherwise a subquery on the
                // same table loses its inferred FROM clause
                app.setContext(null);
                app.append(value);
                app.setContext(newContext);
                valueDelimiter = ",";
            }
            app.append(")");
            rowDelimiter = ",";
        }
    }

    @Override
    public void validate(ValidationContext vContext) throws ValidationException {
    }

    public SqlObjectList<SqlObjectList<SqlObject>> getQueryValues() {
        return queryValues;
    }

    public Converter<Object, SqlObject> getValueToObjectConverter() {
        return valueToObjectConverter;
    }

    public void setNeedEscapeQuotes(boolean needEscapeQuotes) {
        this.needEscapeQuotes = needEscapeQuotes;
    }

}
