package computing.example;

import java.io.Serializable;
import java.util.List;

/** Задача проекта: требуемые навыки, сложность и дедлайн. */
public record ProjectTask(String title, List<String> requiredSkills, int complexity, int deadlineDays)
        implements Serializable {}
