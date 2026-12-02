package com.inkly.ui

data class NoteTemplate(val name: String, val body: String)

object Templates {
    val list = listOf(
        NoteTemplate("空白", ""),
        NoteTemplate(
            "会议",
            "## 议题\n\n## 讨论\n\n## 结论\n\n## 待办\n- [ ] \n"
        ),
        NoteTemplate(
            "读书",
            "## 书名\n\n## 摘要\n\n## 金句\n> \n\n## 感想\n\n## 待办\n- [ ] \n"
        ),
        NoteTemplate(
            "周报",
            "## 本周完成\n- \n\n## 下周计划\n- \n\n## 问题与风险\n- \n"
        ),
        NoteTemplate(
            "灵感",
            "## 一句话\n\n## 展开\n\n## 下一步\n- [ ] \n"
        )
    )
}
