package fm;

import java.util.Map;
import static fm.Rules.*;

/** 只允许更新这些个人字段，两个身份标识始终由注册流程管理。 */
final class PatientProfile {
    final String name;
    final String sex;
    final String phone;

    PatientProfile(Map<String,String> fields) {
        name=field(fields.get("pname"),20,"姓名");
        sex=fields.get("sex");
        phone=fields.get("phone");
        check(phone!=null && phone.matches("1[3-9][0-9]{9}"),"手机号格式错误");
        check("M".equals(sex)||"F".equals(sex),"性别只能为 M 或 F");
    }
}
