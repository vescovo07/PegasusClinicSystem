package fm;

import static fm.Rules.*;

/** 表单和工作簿共用同一套医生资料约束。 */
final class Doctor {
    final String id;
    final String name;
    final String department;
    final String specialty;

    Doctor(String id,String name,String department,String specialty) {
        this.id=digits(id,8);
        this.name=field(name,20,"医生姓名");
        this.department=field(department,30,"科室");
        this.specialty=field(specialty,200,"专长");
    }
}
