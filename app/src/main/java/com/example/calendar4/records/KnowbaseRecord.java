package com.example.calendar4.records;

import java.io.Serializable;
import java.util.Date;

public class KnowbaseRecord implements Serializable {
    public Integer id;
    public String Title; // Название
    public String Category; // Категория
    public String Content; // Содержание
    public String Comment; // Комментарий
    public Date DateCreated; // Дата создания
    public Date DateModified; // Дата изменения
    public String AuthorID; // ID Автора (из "Ведущий" в CALPARAM)
    public String AuthorName; // Автор
    public String LastUpdatedByID; // ID Обновившего
    public String LastUpdatedBy; // Обновивший

    public KnowbaseRecord() {
    }

    public KnowbaseRecord(String title, String category, String content, String comment) {
        this.Title = title;
        this.Category = category;
        this.Content = content;
        this.Comment = comment;
    }
}
