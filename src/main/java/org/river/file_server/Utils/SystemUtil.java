package org.river.file_server.Utils;

import org.river.file_server.entity.SystemInfo;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.Properties;

public class SystemUtil {
    public static SystemInfo getSystemInfo() {
        SystemInfo systemInfo = new SystemInfo();
        systemInfo.setOperationSystemName(System.getProperty("os.name"));
        if (systemInfo.getOperationSystemName().equals("Linux")) {
            systemInfo.setOperationSystemName(getLinuxDistribution());
        }
        System.out.println(systemInfo.getOperationSystemName());
        File file = new File("/");
        systemInfo.setTotalSpace(file.getTotalSpace());
        systemInfo.setUsedSpace(file.getTotalSpace() - file.getUsableSpace());
        systemInfo.setFreeSpace(file.getFreeSpace());
        return systemInfo;
    }

    public static String getLinuxDistribution() {
        try {
            // 尝试读取标准的 os-release 文件
            List<String> lines = Files.readAllLines(Paths.get("/etc/os-release"));
            for (String line : lines) {
                // PRETTY_NAME 通常包含最完整的名称，如 "Arch Linux"
                if (line.startsWith("PRETTY_NAME=")) {
                    return line.replace("PRETTY_NAME=", "").replace("\"", "");
                }
            }
        } catch (IOException e) {
            return "Unknown Linux (could not read /etc/os-release)";
        }
        return "Linux (Generic)";
    }

    public static void main(String[] args) {
//        Properties properties = System.getProperties();
//        properties.forEach((key, value) -> {
//            System.out.println(key + " : " + value);
//        });
        getSystemInfo();
    }
}
