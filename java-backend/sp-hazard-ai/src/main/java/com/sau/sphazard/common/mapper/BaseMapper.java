package com.sau.sphazard.common.mapper;

public interface BaseMapper<T> {

    T selectById(Long id);

    int insert(T entity);

    int updateById(T entity);

    int deleteById(Long id);
}
