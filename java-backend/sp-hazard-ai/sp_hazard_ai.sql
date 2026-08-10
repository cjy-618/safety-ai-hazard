create table annotation_object
(
    id                   bigint auto_increment
        primary key,
    annotation_result_id bigint      default 0                    not null,
    object_no            int         default 0                    not null,
    hazard_type_id       bigint      default 0                    not null,
    shape_type           varchar(16)                              not null,
    x_min                decimal(10, 2)                           null,
    y_min                decimal(10, 2)                           null,
    x_max                decimal(10, 2)                           null,
    y_max                decimal(10, 2)                           null,
    points_json          json                                     null,
    attributes_json      json                                     null,
    created_at           datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_at           datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted           tinyint     default 0                    not null
);

create index idx_annotation_object_annotation_result_id
    on annotation_object (annotation_result_id);

create index idx_annotation_object_created_at
    on annotation_object (created_at);

create index idx_annotation_object_hazard_type_id
    on annotation_object (hazard_type_id);

create index idx_annotation_object_is_deleted
    on annotation_object (is_deleted);

create table annotation_result
(
    id              bigint auto_increment
        primary key,
    task_id         bigint                                   null,
    media_id        bigint      default 0                    not null,
    hazard_type_id  bigint                                   null,
    annotator       varchar(64)                              null,
    tool_name       varchar(64)                              null,
    annotation_type varchar(32)                              not null,
    annotation_json json                                     not null,
    review_status   varchar(16)                              not null,
    version_no      int         default 0                    not null,
    reviewer        varchar(64)                              null,
    reviewed_at     datetime(3)                              null,
    created_at      datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_at      datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted      tinyint     default 0                    not null
);

create index idx_annotation_result_annotation_type
    on annotation_result (annotation_type);

create index idx_annotation_result_annotator
    on annotation_result (annotator);

create index idx_annotation_result_created_at
    on annotation_result (created_at);

create index idx_annotation_result_hazard_type_id
    on annotation_result (hazard_type_id);

create index idx_annotation_result_is_deleted
    on annotation_result (is_deleted);

create index idx_annotation_result_media_id
    on annotation_result (media_id);

create index idx_annotation_result_review_status
    on annotation_result (review_status);

create index idx_annotation_result_task_id
    on annotation_result (task_id);

create table annotation_task
(
    id             bigint auto_increment
        primary key,
    task_no        varchar(64)                              not null,
    batch_id       bigint                                   null,
    task_name      varchar(128)                             not null,
    task_type      varchar(32)                              not null,
    assign_to      varchar(64)                              null,
    priority       varchar(16)                              not null,
    status         varchar(16)                              not null,
    due_time       datetime(3)                              null,
    sample_count   int         default 0                    not null,
    accepted_count int         default 0                    not null,
    rejected_count int         default 0                    not null,
    remark         varchar(500)                             null,
    created_by     varchar(64)                              null,
    created_at     datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_by     varchar(64)                              null,
    updated_at     datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted     tinyint     default 0                    not null,
    constraint uk_annotation_task_task_no
        unique (task_no)
);

create index idx_annotation_task_assign_to
    on annotation_task (assign_to);

create index idx_annotation_task_batch_id
    on annotation_task (batch_id);

create index idx_annotation_task_created_at
    on annotation_task (created_at);

create index idx_annotation_task_due_time
    on annotation_task (due_time);

create index idx_annotation_task_is_deleted
    on annotation_task (is_deleted);

create index idx_annotation_task_priority
    on annotation_task (priority);

create index idx_annotation_task_status
    on annotation_task (status);

create index idx_annotation_task_task_type
    on annotation_task (task_type);

create table collect_batch
(
    id              bigint auto_increment
        primary key,
    batch_no        varchar(64)                              not null,
    batch_name      varchar(128)                             not null,
    source_id       bigint      default 0                    not null,
    org_unit_id     bigint      default 0                    not null,
    site_id         bigint                                   null,
    collect_date    date                                     not null,
    collector       varchar(64)                              null,
    status          varchar(16)                              not null,
    total_count     int         default 0                    not null,
    valid_count     int         default 0                    not null,
    invalid_count   int         default 0                    not null,
    duplicate_count int         default 0                    not null,
    remark          varchar(500)                             null,
    created_at      datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_at      datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted      tinyint     default 0                    not null,
    constraint uk_collect_batch_batch_no
        unique (batch_no)
);

create index idx_collect_batch_collect_date
    on collect_batch (collect_date);

create index idx_collect_batch_created_at
    on collect_batch (created_at);

create index idx_collect_batch_is_deleted
    on collect_batch (is_deleted);

create index idx_collect_batch_org_unit_id
    on collect_batch (org_unit_id);

create index idx_collect_batch_site_id
    on collect_batch (site_id);

create index idx_collect_batch_source_id
    on collect_batch (source_id);

create index idx_collect_batch_status
    on collect_batch (status);

create table data_quality_issue
(
    id            bigint auto_increment
        primary key,
    media_id      bigint      default 0                    not null,
    issue_code    varchar(64)                              not null,
    issue_type    varchar(32)                              not null,
    severity      varchar(16)                              not null,
    status        varchar(16)                              not null,
    detail        varchar(500)                             null,
    identified_by varchar(64)                              null,
    identified_at datetime(3)                              not null,
    resolved_by   varchar(64)                              null,
    resolved_at   datetime(3)                              null,
    created_at    datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_at    datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted    tinyint     default 0                    not null
);

create index idx_data_quality_issue_created_at
    on data_quality_issue (created_at);

create index idx_data_quality_issue_identified_at
    on data_quality_issue (identified_at);

create index idx_data_quality_issue_is_deleted
    on data_quality_issue (is_deleted);

create index idx_data_quality_issue_issue_code
    on data_quality_issue (issue_code);

create index idx_data_quality_issue_issue_type
    on data_quality_issue (issue_type);

create index idx_data_quality_issue_media_id
    on data_quality_issue (media_id);

create index idx_data_quality_issue_status
    on data_quality_issue (status);

create table data_source
(
    id           bigint auto_increment
        primary key,
    source_code  varchar(64)                              not null,
    source_name  varchar(128)                             not null,
    source_type  varchar(32)                              not null,
    site_id      bigint                                   null,
    device_code  varchar(128)                             null,
    owner_org_id bigint                                   null,
    status       varchar(16)                              not null,
    remark       varchar(500)                             null,
    created_at   datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_at   datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted   tinyint     default 0                    not null,
    constraint uk_data_source_source_code
        unique (source_code)
);

create index idx_data_source_created_at
    on data_source (created_at);

create index idx_data_source_device_code
    on data_source (device_code);

create index idx_data_source_is_deleted
    on data_source (is_deleted);

create index idx_data_source_owner_org_id
    on data_source (owner_org_id);

create index idx_data_source_site_id
    on data_source (site_id);

create index idx_data_source_source_type
    on data_source (source_type);

create table dataset
(
    id           bigint auto_increment
        primary key,
    dataset_code varchar(64)                              not null,
    dataset_name varchar(128)                             not null,
    dataset_type varchar(32)                              not null,
    org_unit_id  bigint                                   null,
    scene_scope  varchar(255)                             null,
    status       varchar(16)                              not null,
    description  varchar(500)                             null,
    created_by   varchar(64)                              null,
    created_at   datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_by   varchar(64)                              null,
    updated_at   datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted   tinyint     default 0                    not null,
    constraint uk_dataset_dataset_code
        unique (dataset_code)
);

create index idx_dataset_created_at
    on dataset (created_at);

create index idx_dataset_dataset_name
    on dataset (dataset_name);

create index idx_dataset_dataset_type
    on dataset (dataset_type);

create index idx_dataset_is_deleted
    on dataset (is_deleted);

create index idx_dataset_org_unit_id
    on dataset (org_unit_id);

create index idx_dataset_status
    on dataset (status);

create table dataset_item
(
    id                   bigint auto_increment
        primary key,
    dataset_version_id   bigint      default 0                    not null,
    media_id             bigint      default 0                    not null,
    annotation_result_id bigint                                   null,
    item_status          varchar(16)                              not null,
    remark               varchar(500)                             null,
    created_at           datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_at           datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted           tinyint     default 0                    not null
);

create index idx_dataset_item_annotation_result_id
    on dataset_item (annotation_result_id);

create index idx_dataset_item_created_at
    on dataset_item (created_at);

create index idx_dataset_item_dataset_version_id
    on dataset_item (dataset_version_id);

create index idx_dataset_item_is_deleted
    on dataset_item (is_deleted);

create index idx_dataset_item_item_status
    on dataset_item (item_status);

create index idx_dataset_item_media_id
    on dataset_item (media_id);

create table dataset_split
(
    id                 bigint auto_increment
        primary key,
    dataset_version_id bigint      default 0                    not null,
    dataset_item_id    bigint      default 0                    not null,
    split_type         varchar(16)                              not null,
    split_seed         int                                      null,
    stratified_key     varchar(128)                             null,
    created_at         datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_at         datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted         tinyint     default 0                    not null,
    constraint uk_dataset_split_dataset_item_id
        unique (dataset_item_id)
);

create index idx_dataset_split_created_at
    on dataset_split (created_at);

create index idx_dataset_split_dataset_version_id
    on dataset_split (dataset_version_id);

create index idx_dataset_split_is_deleted
    on dataset_split (is_deleted);

create index idx_dataset_split_split_type
    on dataset_split (split_type);

create table dataset_version
(
    id             bigint auto_increment
        primary key,
    dataset_id     bigint      default 0                    not null,
    version_code   varchar(64)                              not null,
    version_name   varchar(128)                             not null,
    sample_count   int         default 0                    not null,
    train_count    int         default 0                    not null,
    val_count      int         default 0                    not null,
    test_count     int         default 0                    not null,
    build_strategy varchar(64)                              null,
    frozen_flag    tinyint     default 0                    not null,
    description    varchar(500)                             null,
    created_by     varchar(64)                              null,
    created_at     datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_at     datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted     tinyint     default 0                    not null,
    constraint uk_dataset_version_version_code
        unique (version_code)
);

create index idx_dataset_version_created_at
    on dataset_version (created_at);

create index idx_dataset_version_dataset_id
    on dataset_version (dataset_id);

create index idx_dataset_version_is_deleted
    on dataset_version (is_deleted);

create table hazard_level
(
    id             bigint auto_increment
        primary key,
    level_code     varchar(32)                              not null,
    level_name     varchar(64)                              not null,
    risk_score_min int                                      null,
    risk_score_max int                                      null,
    color_code     varchar(16)                              null,
    sort_no        int         default 0                    not null,
    status         varchar(16)                              not null,
    remark         varchar(500)                             null,
    created_at     datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_at     datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted     tinyint     default 0                    not null,
    constraint uk_hazard_level_level_code
        unique (level_code)
);

create index idx_hazard_level_created_at
    on hazard_level (created_at);

create index idx_hazard_level_is_deleted
    on hazard_level (is_deleted);

create table hazard_scene
(
    id             bigint auto_increment
        primary key,
    scene_code     varchar(64)                              not null,
    scene_name     varchar(128)                             not null,
    scene_category varchar(32)                              not null,
    description    varchar(500)                             null,
    sort_no        int         default 0                    not null,
    status         varchar(16)                              not null,
    created_at     datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_at     datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted     tinyint     default 0                    not null,
    constraint uk_hazard_scene_scene_code
        unique (scene_code)
);

create index idx_hazard_scene_created_at
    on hazard_scene (created_at);

create index idx_hazard_scene_is_deleted
    on hazard_scene (is_deleted);

create index idx_hazard_scene_scene_category
    on hazard_scene (scene_category);

create table hazard_type
(
    id               bigint auto_increment
        primary key,
    type_code        varchar(64)                              not null,
    type_name        varchar(128)                             not null,
    type_category    varchar(16)                              not null,
    hazard_scene_id  bigint                                   null,
    default_level_id bigint                                   null,
    object_type      varchar(32)                              null,
    behavior_flag    tinyint     default 0                    not null,
    description      varchar(500)                             null,
    status           varchar(16)                              not null,
    created_at       datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_at       datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted       tinyint     default 0                    not null,
    constraint uk_hazard_type_type_code
        unique (type_code)
);

create index idx_hazard_type_created_at
    on hazard_type (created_at);

create index idx_hazard_type_default_level_id
    on hazard_type (default_level_id);

create index idx_hazard_type_hazard_scene_id
    on hazard_type (hazard_scene_id);

create index idx_hazard_type_is_deleted
    on hazard_type (is_deleted);

create index idx_hazard_type_type_category
    on hazard_type (type_category);

create index idx_hazard_type_type_name
    on hazard_type (type_name);

create table inference_result
(
    id              bigint auto_increment
        primary key,
    task_id         bigint      default 0                    not null,
    result_no       int         default 0                    not null,
    hazard_type_id  bigint      default 0                    not null,
    hazard_level_id bigint                                   null,
    score           decimal(5, 2)                            null,
    confidence      decimal(5, 2)                            null,
    bbox_json       json                                     null,
    segment_json    json                                     null,
    reason_text     varchar(1000)                            null,
    rule_match_json json                                     null,
    raw_result_json json                                     null,
    created_at      datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_at      datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted      tinyint     default 0                    not null
);

create index idx_inference_result_created_at
    on inference_result (created_at);

create index idx_inference_result_hazard_level_id
    on inference_result (hazard_level_id);

create index idx_inference_result_hazard_type_id
    on inference_result (hazard_type_id);

create index idx_inference_result_is_deleted
    on inference_result (is_deleted);

create index idx_inference_result_task_id
    on inference_result (task_id);

create table inference_task
(
    id               bigint auto_increment
        primary key,
    task_no          varchar(64)                              not null,
    biz_id           varchar(64)                              null,
    media_id         bigint      default 0                    not null,
    org_unit_id      bigint      default 0                    not null,
    site_id          bigint                                   null,
    request_source   varchar(32)                              not null,
    prompt_text      varchar(1000)                            null,
    model_version_id bigint                                   null,
    status           varchar(16)                              not null,
    retry_count      int         default 0                    not null,
    requested_by     varchar(64)                              null,
    requested_at     datetime(3)                              not null,
    finished_at      datetime(3)                              null,
    error_code       varchar(64)                              null,
    error_message    varchar(500)                             null,
    created_at       datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_at       datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted       tinyint     default 0                    not null,
    constraint uk_inference_task_task_no
        unique (task_no)
);

create index idx_inference_task_biz_id
    on inference_task (biz_id);

create index idx_inference_task_created_at
    on inference_task (created_at);

create index idx_inference_task_is_deleted
    on inference_task (is_deleted);

create index idx_inference_task_media_id
    on inference_task (media_id);

create index idx_inference_task_model_version_id
    on inference_task (model_version_id);

create index idx_inference_task_org_unit_id
    on inference_task (org_unit_id);

create index idx_inference_task_request_source
    on inference_task (request_source);

create index idx_inference_task_requested_at
    on inference_task (requested_at);

create index idx_inference_task_site_id
    on inference_task (site_id);

create index idx_inference_task_status
    on inference_task (status);

create table media_hazard_rel
(
    id             bigint auto_increment
        primary key,
    media_id       bigint      default 0                    not null,
    hazard_type_id bigint      default 0                    not null,
    tag_source     varchar(16)                              not null,
    confidence     decimal(5, 2)                            null,
    tag_status     varchar(16)                              not null,
    remark         varchar(500)                             null,
    created_at     datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_at     datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted     tinyint     default 0                    not null,
    constraint uk_media_hazard
        unique (media_id, hazard_type_id)
);

create index idx_media_hazard_rel_created_at
    on media_hazard_rel (created_at);

create index idx_media_hazard_rel_is_deleted
    on media_hazard_rel (is_deleted);

create index idx_media_hazard_rel_tag_source
    on media_hazard_rel (tag_source);

create index idx_media_hazard_rel_tag_status
    on media_hazard_rel (tag_status);

create table model_version
(
    id          bigint auto_increment
        primary key,
    model_code  varchar(64)                              not null,
    model_name  varchar(128)                             not null,
    model_type  varchar(32)                              not null,
    framework   varchar(64)                              null,
    version_tag varchar(64)                              not null,
    deploy_env  varchar(32)                              null,
    service_url varchar(255)                             null,
    status      varchar(16)                              not null,
    config_json json                                     null,
    created_at  datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_at  datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted  tinyint     default 0                    not null,
    constraint uk_model_version_model_code
        unique (model_code)
);

create index idx_model_version_created_at
    on model_version (created_at);

create index idx_model_version_is_deleted
    on model_version (is_deleted);

create index idx_model_version_model_type
    on model_version (model_type);

create index idx_model_version_status
    on model_version (status);

create index idx_model_version_version_tag
    on model_version (version_tag);

create table org_unit
(
    id         bigint auto_increment
        primary key,
    parent_id  bigint                                   null,
    org_code   varchar(64)                              not null,
    org_name   varchar(128)                             not null,
    org_type   varchar(32)                              not null,
    sort_no    int         default 0                    not null,
    status     varchar(16)                              not null,
    remark     varchar(500)                             null,
    created_by varchar(64)                              null,
    created_at datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_by varchar(64)                              null,
    updated_at datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted tinyint     default 0                    not null,
    constraint uk_org_unit_org_code
        unique (org_code)
);

create index idx_org_unit_created_at
    on org_unit (created_at);

create index idx_org_unit_is_deleted
    on org_unit (is_deleted);

create index idx_org_unit_org_type
    on org_unit (org_type);

create index idx_org_unit_parent_id
    on org_unit (parent_id);

create table platform_push_log
(
    id             bigint auto_increment
        primary key,
    biz_type       varchar(32)                              not null,
    biz_id         bigint      default 0                    not null,
    request_id     varchar(64)                              not null,
    target_system  varchar(64)                              not null,
    push_url       varchar(255)                             null,
    request_json   json                                     null,
    response_json  json                                     null,
    push_status    varchar(16)                              not null,
    retry_count    int         default 0                    not null,
    last_push_time datetime(3)                              null,
    created_at     datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_at     datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted     tinyint     default 0                    not null,
    constraint uk_platform_push_log_request_id
        unique (request_id)
);

create index idx_platform_push_log_biz_id
    on platform_push_log (biz_id);

create index idx_platform_push_log_biz_type
    on platform_push_log (biz_type);

create index idx_platform_push_log_created_at
    on platform_push_log (created_at);

create index idx_platform_push_log_is_deleted
    on platform_push_log (is_deleted);

create index idx_platform_push_log_last_push_time
    on platform_push_log (last_push_time);

create index idx_platform_push_log_push_status
    on platform_push_log (push_status);

create index idx_platform_push_log_target_system
    on platform_push_log (target_system);

create table raw_media
(
    id               bigint auto_increment
        primary key,
    media_no         varchar(64)                              not null,
    batch_id         bigint      default 0                    not null,
    source_id        bigint      default 0                    not null,
    org_unit_id      bigint      default 0                    not null,
    site_id          bigint                                   null,
    file_name        varchar(255)                             not null,
    file_url         varchar(600)                             not null,
    thumb_url        varchar(600)                             null,
    file_type        varchar(16)                              not null,
    file_suffix      varchar(16)                              null,
    file_size        bigint                                   null,
    file_hash        varchar(128)                             not null,
    width            int                                      null,
    height           int                                      null,
    shoot_time       datetime(3)                              null,
    collect_time     datetime(3)                              not null,
    collect_location varchar(255)                             null,
    device_code      varchar(128)                             null,
    quality_status   varchar(16)                              not null,
    clean_status     varchar(16)                              not null,
    sensitive_flag   tinyint     default 0                    not null,
    meta_json        json                                     null,
    remark           varchar(500)                             null,
    created_at       datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_at       datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted       tinyint     default 0                    not null,
    constraint uk_raw_media_file_hash
        unique (file_hash),
    constraint uk_raw_media_media_no
        unique (media_no)
);

create index idx_raw_media_batch_id
    on raw_media (batch_id);

create index idx_raw_media_clean_status
    on raw_media (clean_status);

create index idx_raw_media_collect_time
    on raw_media (collect_time);

create index idx_raw_media_created_at
    on raw_media (created_at);

create index idx_raw_media_device_code
    on raw_media (device_code);

create index idx_raw_media_file_type
    on raw_media (file_type);

create index idx_raw_media_is_deleted
    on raw_media (is_deleted);

create index idx_raw_media_org_unit_id
    on raw_media (org_unit_id);

create index idx_raw_media_quality_status
    on raw_media (quality_status);

create index idx_raw_media_shoot_time
    on raw_media (shoot_time);

create index idx_raw_media_site_id
    on raw_media (site_id);

create index idx_raw_media_source_id
    on raw_media (source_id);

create table review_record
(
    id                   bigint auto_increment
        primary key,
    task_id              bigint      default 0                    not null,
    inference_result_id  bigint                                   null,
    review_status        varchar(16)                              not null,
    review_status_text   varchar(32) default '待复核'             not null,
    final_hazard_type_id bigint                                   null,
    final_level_id       bigint                                   null,
    review_comment       varchar(1000)                            null,
    reviewer             varchar(64)                              not null,
    review_time          datetime(3)                              not null,
    created_at           datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_at           datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted           tinyint     default 0                    not null
);

create index idx_review_record_created_at
    on review_record (created_at);

create index idx_review_record_final_hazard_type_id
    on review_record (final_hazard_type_id);

create index idx_review_record_final_level_id
    on review_record (final_level_id);

create index idx_review_record_inference_result_id
    on review_record (inference_result_id);

create index idx_review_record_is_deleted
    on review_record (is_deleted);

create index idx_review_record_review_status
    on review_record (review_status);

create index idx_review_record_review_time
    on review_record (review_time);

create index idx_review_record_reviewer
    on review_record (reviewer);

create index idx_review_record_task_id
    on review_record (task_id);

create table site
(
    id          bigint auto_increment
        primary key,
    org_unit_id bigint      default 0                    not null,
    site_code   varchar(64)                              not null,
    site_name   varchar(128)                             not null,
    site_type   varchar(32)                              not null,
    address     varchar(255)                             null,
    longitude   decimal(10, 6)                           null,
    latitude    decimal(10, 6)                           null,
    status      varchar(16)                              not null,
    remark      varchar(500)                             null,
    created_by  varchar(64)                              null,
    created_at  datetime(3) default CURRENT_TIMESTAMP(3) not null,
    updated_by  varchar(64)                              null,
    updated_at  datetime(3) default CURRENT_TIMESTAMP(3) not null on update CURRENT_TIMESTAMP(3),
    is_deleted  tinyint     default 0                    not null,
    constraint uk_site_site_code
        unique (site_code)
);

create index idx_site_created_at
    on site (created_at);

create index idx_site_is_deleted
    on site (is_deleted);

create index idx_site_org_unit_id
    on site (org_unit_id);

create index idx_site_site_type
    on site (site_type);

create table sys_permission
(
    id          int unsigned auto_increment
        primary key,
    perm_name   varchar(100)                           not null,
    perm_code   varchar(200)                           not null,
    perm_type   varchar(20)                            not null,
    path        varchar(255)                           null,
    method      varchar(10)                            null,
    parent_id   int unsigned default '0'               not null,
    status      tinyint      default 1                 not null,
    create_time datetime     default (now())           null,
    update_time datetime     default CURRENT_TIMESTAMP null on update CURRENT_TIMESTAMP,
    constraint perm_code
        unique (perm_code)
);

create table sys_role
(
    id          int unsigned auto_increment
        primary key,
    role_name   varchar(50)                        not null,
    role_code   varchar(50)                        not null,
    status      tinyint  default 1                 not null,
    description varchar(255)                       null,
    create_time datetime default (now())           null,
    update_time datetime default CURRENT_TIMESTAMP null on update CURRENT_TIMESTAMP,
    constraint role_code
        unique (role_code)
);

create table sys_role_permission
(
    role_id     int unsigned                       not null,
    perm_id     int unsigned                       not null,
    create_time datetime default CURRENT_TIMESTAMP not null,
    update_time datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP,
    primary key (role_id, perm_id)
);

create table sys_user
(
    id          int unsigned auto_increment
        primary key,
    username    varchar(50)                        not null,
    phone       varchar(20)                        null,
    password    varchar(60)                        not null,
    status      tinyint  default 1                 not null,
    create_time datetime default CURRENT_TIMESTAMP not null,
    update_time datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP,
    constraint phone
        unique (phone),
    constraint sys_user_pk
        unique (username)
);

create table sys_user_role
(
    user_id     int unsigned                       not null,
    role_id     int unsigned                       not null,
    create_time datetime default CURRENT_TIMESTAMP not null,
    update_time datetime default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP,
    primary key (user_id, role_id)
);

