<template>
  <div class="page-container">
    <h1 class="sr-only">学生管理</h1>
    <div class="filter-container user-filter">
      <el-form :inline="true" :model="listQuery" @keyup.enter="handleSearch">
        <el-form-item label="用户ID">
          <el-input
            v-model.number="listQuery.userId"
            placeholder="输入用户ID"
            clearable
            style="width: 100px"
            @clear="handleSearch"
          />
        </el-form-item>

        <el-form-item label="手机号">
          <el-input
            v-model="listQuery.phoneNumber"
            placeholder="输入手机号"
            clearable
            style="width: 140px"
            @clear="handleSearch"
          />
        </el-form-item>

        <el-form-item label="学校">
          <el-select
            v-model="listQuery.schoolId"
            placeholder="选择学校"
            clearable
            style="width: 160px"
            @change="handleSearch"
          >
            <el-option
              v-for="school in schoolOptions"
              :key="school.schoolId"
              :label="school.schoolName"
              :value="school.schoolId"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="学号">
          <el-input
            v-model="listQuery.studentId"
            placeholder="输入学号"
            clearable
            style="width: 120px"
            @clear="handleSearch"
          />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="resetSearch">重置</el-button>
        </el-form-item>
        <el-form-item class="filter-end">
          <el-button type="primary" @click="handleCreate">新增用户</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="table-card">
      <!-- 加载失败态：与空态区分，给出重试入口 -->
      <div v-if="listError" class="list-error">
        <span>用户列表加载失败，请检查网络后重试</span>
        <el-button size="small" @click="fetchData">重试</el-button>
      </div>
      <el-table
        ref="tableRef"
        v-else
        v-loading="listLoading"
        :data="userList"
        fit
        highlight-current-row
        aria-label="用户列表"
        empty-text="暂无数据，试试调整筛选条件"
        :aria-describedby="captionId"
        @sort-change="onSortChange"
      >
        <el-table-column prop="userId" label="ID" min-width="80" />
        <el-table-column label="头像" width="80">
          <template #default="{ row }">
            <el-avatar :size="36" :src="row.avatar" class="user-table-avatar">
              <span>{{ (row.phoneNumber || '?').slice(-2) }}</span>
            </el-avatar>
          </template>
        </el-table-column>
        <el-table-column prop="phoneNumber" label="手机号" min-width="150" />
        <el-table-column label="学校" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.schools?.schoolName || '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="studentId" label="学号" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.studentId || '-' }}</template>
        </el-table-column>
        <el-table-column prop="campusCard" label="校园卡号" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ row.campusCard || '-' }}</template>
        </el-table-column>
        <el-table-column prop="balance" label="余额" min-width="120" align="right" sortable>
          <template #default="{ row }">￥{{ formatAmount(row.balance, '-') }}</template>
        </el-table-column>
        <el-table-column prop="createdAt" label="注册时间" min-width="180" sortable>
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button link size="small" @click="handleEdit(row)">编辑</el-button>
            <el-button
              link
              type="danger"
              size="small"
              :loading="deletingId === row.userId"
              @click="handleDelete(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
        <template #append>
          <span :id="captionId" class="sr-only">用户列表</span>
        </template>
      </el-table>
      <div class="pagination-bar">
        <el-pagination
          background
          :current-page="listQuery.page"
          :page-size="listQuery.size"
          :page-sizes="pageSizes"
          :total="total"
          layout="total, sizes, prev, pager, next"
          @size-change="handleSizeChange"
          @current-change="handlePageChange"
        />
      </div>
    </div>

    <el-dialog
      :title="dialogType === 'create' ? '新增用户' : '编辑用户'"
      v-model="dialogVisible"
      width="min(600px, 94vw)"
      @closed="handleDialogClosed"
    >
      <el-form ref="formRef" :model="tempUser" label-width="min(100px, 94vw)" :rules="rules">
        <el-form-item label="学校" prop="schoolId">
          <el-select v-model="tempUser.schoolId" placeholder="请选择学校" filterable>
            <el-option
              v-for="school in schoolOptions"
              :key="school.schoolId"
              :label="school.schoolName"
              :value="school.schoolId"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="手机号" prop="phoneNumber">
          <el-input
            v-model="tempUser.phoneNumber"
            placeholder="请输入手机号"
            :disabled="dialogType === 'edit'"
          />
        </el-form-item>

        <el-form-item label="学号" prop="studentId">
          <el-input v-model="tempUser.studentId" placeholder="请输入学号" />
        </el-form-item>

        <el-form-item label="校园卡号">
          <el-input v-model="tempUser.campusCard" placeholder="请输入校园卡号" />
        </el-form-item>

        <el-form-item label="密码" prop="password" v-if="dialogType === 'create'">
          <el-input
            v-model="tempUser.password"
            type="password"
            placeholder="请输入密码"
            show-password
          />
        </el-form-item>

        <!-- prop 缺失会导致 rules 不生效：编辑态可提交 1 位密码（评审 P1） -->
        <el-form-item label="修改密码" prop="password" v-if="dialogType === 'edit'">
          <el-input
            v-model="tempUser.password"
            type="password"
            placeholder="留空则不修改密码"
            show-password
          />
        </el-form-item>

        <!-- 移动管理授权：仅超管可见（后端同样门禁，双重防提权）；
             非超管提交时剥离该字段，避免把「未改动」误判为「变更授权」触发提权校验 -->
        <el-form-item v-if="dialogType === 'edit' && isSuperAdmin" label="移动管理权限">
          <el-select
            v-model="tempUser.mobilePerms"
            multiple
            clearable
            placeholder="不选则无任何移动管理权限"
          >
            <el-option
              v-for="perm in mobileAdminPermOptions"
              :key="perm.value"
              :label="perm.label"
              :value="perm.value"
            />
          </el-select>
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">确认</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { friendlyErrorMessage } from '@/utils/errors';
import { ref, reactive, computed, onMounted } from 'vue';
import { ElMessage } from 'element-plus';
import { getUserList, addUser, updateUser, deleteUser } from '@/api/user';
import { schoolOptionsCache } from '@/utils/optionCache';
import { formatAmount, formatTime } from '@/utils/format';
import { useTableList } from '@/composables/useTableList';
import { useConfirm } from '@/composables/useConfirm';
import { passwordLengthRule } from '@/utils/validators';
import { MOBILE_ADMIN_PERM_OPTIONS } from '@/constants/dict';
import { useAuthStore } from '@/stores/auth';
import logger from '@/utils/logger';
import { useTableA11y } from '@/composables/useTableA11y';

const tableRef = ref(null);

const authStore = useAuthStore();

// 移动管理授权仅超管可操作（与后端 isSuperAdmin 门禁同口径：roles.role_name=root）
const isSuperAdmin = computed(() => authStore.role === 'root');
const mobileAdminPermOptions = MOBILE_ADMIN_PERM_OPTIONS;

const { captionId, onSortChange } = useTableA11y('user-list', tableRef);

const formRef = ref(null);
const deletingId = ref(null); // 行内「删除」按钮 loading，防连点

// 弹窗关闭后清理：resetFields 归位 + clearValidate 清除校验红字，
// 避免下次打开时上次未通过的校验残留（评审：弹窗关闭清理不一致）
const handleDialogClosed = () => {
  formRef.value?.resetFields();
  formRef.value?.clearValidate();
};
const dialogVisible = ref(false);
const dialogType = ref('create');
const submitting = ref(false); // 确认按钮 loading，防连点

const {
  list: userList,
  total,
  listLoading,
  listError,
  listQuery,
  pageSizes,
  fetchData,
  fetchDataAfterDelete,
  handleSearch,
  resetSearch,
  handlePageChange,
  handleSizeChange,
} = useTableList({
  fetchApi: getUserList,
  baseQuery: {
    userId: null,
    schoolId: null,
    phoneNumber: '',
    studentId: '',
    campusCard: '',
  },
  buildParams: (q) => ({
    ...q,
    userId: q.userId || undefined,
    schoolId: q.schoolId || undefined,
  }),
  errorMsg: '获取用户列表失败',
});

// 学校下拉选项（模块级缓存：首次拉取后复用，不再每次进页面 size:1000 全量拉取）
const schoolOptions = ref([]);

const tempUser = reactive({
  userId: null,
  schoolId: null,
  phoneNumber: '',
  studentId: '',
  campusCard: '',
  password: '',
  balance: 0,
  mobilePerms: [],
});

const rules = reactive({
  schoolId: [{ required: true, message: '请选择学校', trigger: 'change' }],
  phoneNumber: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    {
      pattern: /^(?:\+86)?1[3-9]\d{9}$/,
      message: '手机号格式不正确',
      trigger: 'blur',
    },
  ],
  studentId: [{ required: true, message: '请输入学号', trigger: 'blur' }],
  password: [
    {
      // 新增必填；编辑态留空 = 不修改密码（自定义 validator，避免 required 误伤编辑场景）
      validator: (rule, value, callback) => {
        if (dialogType.value === 'create' && !value) {
          callback(new Error('请输入密码'));
          return;
        }
        callback();
      },
      trigger: 'blur',
    },
    // 与登录页共用同一规则（utils/validators）：async-validator 对空值自动跳过，
    // 编辑态留空不报错，非空时校验 6-16 位
    passwordLengthRule(),
  ],
});

onMounted(() => {
  fetchSchools();
  fetchData();
});

const fetchSchools = async () => {
  try {
    schoolOptions.value = await schoolOptionsCache.load();
  } catch (error) {
    // 与 LockerList 同场景对齐：下拉拉取失败弹 toast（此前仅 logger 静默，筛选不可用无从归因）
    logger.error('获取学校列表失败:', error);
    ElMessage.error(friendlyErrorMessage(error, '获取学校列表失败'));
  }
};

const handleCreate = () => {
  dialogType.value = 'create';
  dialogVisible.value = true;
  Object.assign(tempUser, {
    userId: null,
    schoolId: null,
    phoneNumber: '',
    studentId: '',
    campusCard: '',
    password: '',
    balance: 0,
    mobilePerms: [],
  });
};

const handleEdit = (row) => {
  dialogType.value = 'edit';
  dialogVisible.value = true;
  Object.assign(tempUser, {
    ...row,
    schoolId: row.schools?.schoolId,
    password: '',
    mobilePerms: [...(row.mobilePerms || [])],
  });
};

const submitForm = async () => {
  const valid = await formRef.value.validate().catch(() => false);
  if (!valid) return;

  // 入口锁：validate 期间双击不再叠加确认弹窗或重复提交（对齐 SysConfigList 的锁先于 validate 语义）
  if (submitting.value) return;
  submitting.value = true;
  try {
    // 修改密码静默提交无确认（评审 P3）：填了非空密码时二次确认，防止误改锁定用户
    if (dialogType.value === 'edit' && tempUser.password) {
      const confirmed = await useConfirm(
        `确认修改用户 ${tempUser.phoneNumber} 的登录密码吗？`,
        '修改密码'
      );
      if (!confirmed) return;
    }

    // 非超管剥离移动授权字段：后端仅超管可变更，避免「未改动」被当成变更而拒绝
    const payload = { ...tempUser };
    if (!isSuperAdmin.value) {
      delete payload.mobilePerms;
    }
    if (dialogType.value === 'create') {
      await addUser(payload);
      ElMessage.success('新增成功');
      // 写操作留痕对齐其他页（成功 info / 失败 error）；手机号等敏感字段不入日志
      logger.info(
        '新增学生成功',
        `userId=${tempUser.userId ?? '-'}`,
        `schoolId=${tempUser.schoolId}`
      );
    } else {
      await updateUser(payload);
      ElMessage.success('修改成功');
      logger.info('修改学生成功', `userId=${tempUser.userId}`);
    }
    dialogVisible.value = false;
    fetchData();
  } catch (error) {
    logger.error(
      '学生提交失败:',
      `type=${dialogType.value}`,
      `userId=${tempUser.userId ?? '-'}`,
      error
    );
    ElMessage.error(friendlyErrorMessage(error, '操作失败'));
  } finally {
    submitting.value = false;
  }
};

const handleDelete = async (row) => {
  // 入口守卫：确认/请求在途时忽略再次点击，防双击把多个确认弹窗排进队列
  if (deletingId.value) return;
  deletingId.value = row.userId;
  try {
    // 确认弹窗：取消/关闭静默返回 false，统一走 useConfirm（评审 #23）
    const confirmed = await useConfirm(`确认删除用户 ${row.phoneNumber} 吗？`);
    if (!confirmed) return;
    await deleteUser(row.userId);
    ElMessage.success('删除成功');
    logger.info('删除学生成功', `userId=${row.userId}`);
    fetchDataAfterDelete();
  } catch (error) {
    logger.error('删除学生失败:', `userId=${row.userId}`, error);
    ElMessage.error(friendlyErrorMessage(error, '删除失败'));
  } finally {
    deletingId.value = null;
  }
};
</script>

<style scoped>
/* 学生筛选字段收窄后全条单行，筛选卡高度减半 */
.user-filter :deep(.el-form-item) {
  margin-right: 10px;
}

.user-table-avatar {
  background: var(--color-primary);
  /* 主色底上的白字 → on-primary token */
  color: var(--color-on-primary);
  font-size: 12px;
  font-weight: 600;
}
</style>
