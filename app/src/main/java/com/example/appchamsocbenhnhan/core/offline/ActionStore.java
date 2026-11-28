package com.example.appchamsocbenhnhan.core.offline;

import java.util.List;

public interface ActionStore {

    List<PendingAction> readAll();

    void writeAll(List<PendingAction> actions);

    void clear();
}
