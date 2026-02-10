package com.yunji.test;



public interface NumberService {

    void addNumber(Integer number);

    void deleteNumber(Integer number);

    void updateNumber(Integer oldNumber, Integer newNumber);

    Integer getNumber(Integer number);
}
