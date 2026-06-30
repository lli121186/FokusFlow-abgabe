package ch.fokusflow.auth.model;

import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.type.descriptor.ValueBinder;
import org.hibernate.type.descriptor.ValueExtractor;
import org.hibernate.usertype.UserType;
import java.io.Serializable;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class PostgresEnumUserRoleType implements UserType<UserRole> {

    @Override
    public int getSqlType() {
        return java.sql.Types.OTHER;
    }

    @Override
    public Class<UserRole> returnedClass() {
        return UserRole.class;
    }

    @Override
    public boolean equals(UserRole x, UserRole y) {
        return x == y;
    }

    @Override
    public int hashCode(UserRole x) {
        return x == null ? 0 : x.hashCode();
    }

    @Override
    public UserRole nullSafeGet(ResultSet rs, int position, SharedSessionContractImplementor session, Object owner) throws SQLException {
        String value = rs.getString(position);
        if (value == null) {
            return null;
        }
        return UserRole.valueOf(value);
    }

    @Override
    public void nullSafeSet(PreparedStatement st, UserRole value, int index, SharedSessionContractImplementor session) throws SQLException {
        if (value == null) {
            st.setNull(index, java.sql.Types.OTHER);
        } else {
            st.setObject(index, value.name(), java.sql.Types.OTHER);
        }
    }

    @Override
    public UserRole deepCopy(UserRole value) {
        return value;
    }

    @Override
    public boolean isMutable() {
        return false;
    }

    @Override
    public Serializable disassemble(UserRole value) {
        return value == null ? null : value.toString();
    }

    @Override
    public UserRole assemble(Serializable cached, Object owner) {
        return cached == null ? null : UserRole.valueOf((String) cached);
    }
}
