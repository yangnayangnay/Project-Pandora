package com.example.project_pandora.ui.crm;

import java.util.function.Function;

final class CrmExportCounts {
    final int rows, people, orders, linked, mallOnly, customerOnly;

    CrmExportCounts(Function<String,String> header) {
        rows = count(header,"Row");
        people = count(header,"Person");
        orders = count(header,"Order");
        linked = count(header,"Linked");
        mallOnly = count(header,"Mall-Only");
        customerOnly = count(header,"Customer-Only");
        if (count(header,"Customer") != linked + customerOnly || people != linked + customerOnly + mallOnly
                || rows < people || rows < orders || rows > orders + people || (people == 0 && rows != 0))
            throw new IllegalArgumentException();
    }

    private static int count(Function<String,String> header,String key) {
        int n = Integer.parseInt(header.apply("X-Export-"+key+"-Count"));
        if (n < 0 || n > 1_048_575) throw new IllegalArgumentException();
        return n;
    }
}
