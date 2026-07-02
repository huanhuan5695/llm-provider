import React, { useEffect, useMemo, useState } from 'react';
import { createRoot } from 'react-dom/client';
import './styles.css';

const API_BASE_URL = 'http://localhost:8080';
const CONSOLE_USER_STORAGE_KEY = 'llm-provider-console-user';

type SectionKey =
  | 'dashboard'
  | 'users'
  | 'providers'
  | 'models'
  | 'api-keys'
  | 'request-rules'
  | 'response-rules'
  | 'usage-extraction'
  | 'invocation-logs';

type Section = {
  key: SectionKey;
  label: string;
  title: string;
  description: string;
  action: string;
  phase: string;
  icon: IconName;
  items: Array<{ title: string; body: string; status: string }>;
};

type IconName =
  | 'home'
  | 'users'
  | 'provider'
  | 'model'
  | 'key'
  | 'request'
  | 'response'
  | 'usage'
  | 'logs'
  | 'plus'
  | 'arrow';

type DashboardData = {
  metrics: {
    requestsToday: number;
    successRate: number;
    avgLatencyMs: number;
    totalTokens: number;
  };
  models: ModelRow[];
  providers: ProviderRow[];
  rules: RuleSummary;
  logs: InvocationLogRow[];
};

type ModelRow = {
  id: number;
  modelCode: string;
  displayName: string;
  providerName: string;
  ownerUsername: string;
  protocolType: string;
  providerModelCode: string;
  status: string;
  supportStream: boolean;
  createdAt: string;
};

type ProviderRow = {
  id: number;
  name: string;
  providerType: string;
  endpoint: string;
  status: string;
  createdAt: string;
  ownerUsername: string;
};

type ModelOptionRow = {
  id: number;
  providerId: number;
  modelCode: string;
  providerModelCode: string;
  protocolType: string;
  status: string;
};

type ProviderTestResponse = {
  success: boolean;
  stage: string;
  httpStatus?: number;
  latencyMs: number;
  message: string;
  errorCode?: string;
  providerModelCode?: string;
  responsePreview?: string;
};

type UserRow = {
  id: number;
  username: string;
  displayName?: string;
  email?: string;
  status: string;
  root: boolean;
  createdAt: string;
};

type ApiKeyRow = {
  id: number;
  name: string;
  keyPrefix: string;
  status: string;
  createdAt: string;
  expiresAt?: string;
  ownerUsername: string;
};

type ApiKeySecret = {
  id: number;
  name: string;
  keyPrefix: string;
  status: string;
  expiresAt?: string;
  modelCodes: string[];
  token: string;
};

type RuleSummary = {
  requestRules: number;
  responseRules: number;
  usageExtractors: number;
};

type RbacOverview = {
  totalRoles: number;
  totalAssignments: number;
  roles: RbacRoleRow[];
};

type RbacRoleRow = {
  id: number;
  code: string;
  name: string;
  userCount: number;
};

type CurrentUser = {
  id: number;
  username: string;
  displayName?: string;
  email?: string;
  root: boolean;
  roles: string[];
  admin: boolean;
};

type RequestRuleRow = {
  id: number;
  modelCode: string;
  protocolType: string;
  name: string;
  targetPath: string;
  operation: string;
  valueJson?: string;
  priority: number;
  enabled: boolean;
  createdAt: string;
};

type InvocationLogRow = {
  id: number;
  requestId: string;
  createdAt: string;
  modelCode: string;
  username: string;
  totalTokens: number;
  latencyMs: number;
  status: string;
};

type ModuleData = ModelRow[] | ProviderRow[] | UserRow[] | ApiKeyRow[] | RequestRuleRow[] | RuleSummary | InvocationLogRow[] | null;

type CreateModelPayload = {
  modelCode: string;
  displayName: string;
  providerName: string;
  providerType: string;
  endpoint: string;
  providerSecret: string;
  providerModelCode: string;
  protocolType: string;
  supportStream: boolean;
};

type CreateProviderPayload = {
  name: string;
  providerType: string;
  endpoint: string;
  providerSecret: string;
  status: string;
};

type CreateUserPayload = {
  username: string;
  displayName: string;
  email: string;
  password: string;
  roleCode: string;
  status: string;
};

type CreateApiKeyPayload = {
  name: string;
  modelCodes: string[];
  expiresAt: string;
  status: string;
};

type CreateRequestRulePayload = {
  modelCode: string;
  protocolType: string;
  name: string;
  targetPath: string;
  operation: string;
  valueJson: string;
  priority: number;
  enabled: boolean;
};

type CreateActionPayload = CreateModelPayload | CreateProviderPayload | CreateRequestRulePayload | CreateUserPayload | CreateApiKeyPayload;

const emptyDashboard: DashboardData = {
  metrics: {
    requestsToday: 0,
    successRate: 0,
    avgLatencyMs: 0,
    totalTokens: 0
  },
  models: [],
  providers: [],
  rules: {
    requestRules: 0,
    responseRules: 0,
    usageExtractors: 0
  },
  logs: []
};

async function fetchJson<T>(path: string, init?: RequestInit): Promise<T> {
  const headers = new Headers(init?.headers);
  headers.set('Content-Type', 'application/json');
  Object.entries(consoleUserHeaders()).forEach(([key, value]) => headers.set(key, value));

  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...init,
    headers
  });

  if (!response.ok) {
    const message = await response.text();
    throw new Error(message || `接口请求失败: ${response.status}`);
  }

  return response.json() as Promise<T>;
}

function consoleUserHeaders() {
  const username = window.localStorage.getItem(CONSOLE_USER_STORAGE_KEY);
  return username && username.trim() ? { 'X-Console-User': username.trim() } : {};
}

function formatNumber(value: number) {
  return new Intl.NumberFormat('zh-CN').format(value);
}

function formatPercent(value: number) {
  return `${value.toFixed(1)}%`;
}

function formatTokens(value: number) {
  if (value >= 1_000_000) {
    return `${(value / 1_000_000).toFixed(1)}M`;
  }
  if (value >= 1_000) {
    return `${(value / 1_000).toFixed(1)}K`;
  }
  return String(value);
}

function formatTime(value?: string) {
  if (!value) {
    return '-';
  }
  return new Date(value).toLocaleTimeString('zh-CN', {
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit'
  });
}

function defaultProviderTestJson(model?: ModelOptionRow) {
  if (!model) {
    return '{}';
  }

  if (model.protocolType === 'OPENAI_CHAT') {
    return JSON.stringify({
      model: model.providerModelCode,
      messages: [
        {
          role: 'user',
          content: 'ping'
        }
      ],
      max_tokens: 8,
      temperature: 0
    }, null, 2);
  }

  return JSON.stringify({
    model: model.providerModelCode,
    input: 'ping'
  }, null, 2);
}

function canCreateInSection(key: SectionKey, currentUser: CurrentUser | null) {
  if (key === 'users') {
    return Boolean(currentUser?.admin);
  }
  return key === 'dashboard' || key === 'models' || key === 'providers' || key === 'api-keys' || key === 'request-rules';
}

const sections: Section[] = [
  {
    key: 'dashboard',
    label: '首页',
    title: '模型网关控制台',
    description: '管理多协议模型、密钥、整形规则与调用观测。',
    action: '新建模型',
    phase: '总览',
    icon: 'home',
    items: [
      { title: '多协议模型路由', body: '统一承载 OpenAI、Anthropic、豆包、自定义 HTTP 与自研模型。', status: '运行中' },
      { title: '请求参数整形', body: '按模型或供应商配置追加、覆盖、裁剪、移除和重命名规则。', status: '已启用' },
      { title: '响应后处理', body: '在返回前修改 Body 与 Header，并异步写入审计与统计数据。', status: '已接入' },
      { title: 'Token 用量提取', body: '支持 JSONPath、Header、SSE 事件和 Java 扩展拦截器。', status: '校验中' }
    ]
  },
  {
    key: 'users',
    label: '用户管理',
    title: '用户管理',
    description: '维护 root、管理员与普通用户的账号状态、角色和访问边界。',
    action: '创建用户',
    phase: 'RBAC',
    icon: 'users',
    items: [
      { title: 'Root 初始化', body: '服务启动时自动创建高权限 root 账号，并支持首次登录后轮换密码。', status: '已设计' },
      { title: '角色模型', body: 'ROOT、ADMIN、USER 三类角色覆盖平台管理与个人调用场景。', status: '已设计' },
      { title: '账号生命周期', body: '支持创建、禁用、重置凭证、修改资料与审计追踪。', status: '待联调' },
      { title: '资源归属', body: '用户只能管理自己创建的 API Key 与授权模型范围。', status: '已设计' }
    ]
  },
  {
    key: 'providers',
    label: '供应商',
    title: '供应商注册中心',
    description: '配置第三方与自研模型供应商的协议、地址、凭证和超时策略。',
    action: '添加供应商',
    phase: '路由',
    icon: 'provider',
    items: [
      { title: '协议适配器', body: '区分 OpenAI Chat、Responses、Anthropic Messages、豆包 Responses 与自定义协议。', status: '已设计' },
      { title: '凭证隔离', body: '供应商 API Key 与 Base URL 只保存在平台侧，不透传给客户端。', status: '已设计' },
      { title: '超时策略', body: '为同步、异步和流式调用分别设置连接、读取与写入超时。', status: '待配置' },
      { title: '透明切换', body: 'OpenAI 兼容调用方可只替换平台 URL 与 API Key。', status: '已支持' }
    ]
  },
  {
    key: 'models',
    label: '模型广场',
    title: '模型广场',
    description: '把客户端可见模型编码映射到供应商模型，并定义调用策略。',
    action: '发布模型',
    phase: '目录',
    icon: 'model',
    items: [
      { title: '模型别名', body: '例如 qwen-plus-prod 映射到供应商真实模型名。', status: '已设计' },
      { title: '默认参数', body: '配置平台侧默认 temperature、max_tokens、stream 等参数。', status: '已设计' },
      { title: '权限校验', body: '调用前校验用户、API Key、模型范围、状态和有效期。', status: '已设计' },
      { title: '协议选择', body: '每个模型独立选择输入协议与输出后处理链路。', status: '已设计' }
    ]
  },
  {
    key: 'api-keys',
    label: 'API Key',
    title: 'API Key 管理',
    description: '让用户创建面向模型调用的作用域密钥，并记录调用归因。',
    action: '创建 Key',
    phase: '访问',
    icon: 'key',
    items: [
      { title: '作用域密钥', body: '绑定所属用户、模型范围、有效期、状态和最近使用时间。', status: '已设计' },
      { title: '密钥哈希', body: '平台只保存哈希值，明文密钥仅在创建时展示一次。', status: '已设计' },
      { title: '调用归因', body: '每次调用都关联用户、API Key、模型、供应商和请求 ID。', status: '已设计' },
      { title: '轮换策略', body: '支持禁用旧 Key，同时保留历史审计记录。', status: '待实现' }
    ]
  },
  {
    key: 'request-rules',
    label: '请求整形',
    title: '请求整形规则',
    description: '在权限校验后、供应商调用前，对客户端参数做无感知转换。',
    action: '新增规则',
    phase: '前处理',
    icon: 'request',
    items: [
      { title: 'JSON Pointer 定位', body: '精确命中 /temperature、/tools、/metadata/source 等字段。', status: '已实现' },
      { title: '数组追加', body: '对 tools、stop、messages 等数组执行固定追加或前置插入。', status: '已实现' },
      { title: '值变更', body: '支持 set、override、remove、rename、clamp 与 mask。', status: '已实现' },
      { title: '规则排序', body: '模型级、供应商级、全局级规则按优先级稳定执行。', status: '待联调' }
    ]
  },
  {
    key: 'response-rules',
    label: '响应后处理',
    title: '响应后处理',
    description: '模型返回后修改响应 Body/Header，并将统计与审计任务异步化。',
    action: '新增后处理',
    phase: '后处理',
    icon: 'response',
    items: [
      { title: 'Body 转换', body: '在保持协议形态的前提下，补充、覆盖或移除响应字段。', status: '已设计' },
      { title: 'Header 转换', body: '追加 x-request-id、x-provider-latency、x-total-tokens 等 Header。', status: '已设计' },
      { title: '异步埋点', body: '把日志、Token 统计和延迟统计放入异步任务，减少调用链阻塞。', status: '待实现' },
      { title: '流式兼容', body: 'SSE 场景边转发边拦截事件，避免破坏客户端读取节奏。', status: '已设计' }
    ]
  },
  {
    key: 'usage-extraction',
    label: '用量提取',
    title: '用量提取规则',
    description: '针对不同供应商的 JSON、Header 和 SSE 事件抽取 Token 信息。',
    action: '新增提取器',
    phase: '计量',
    icon: 'usage',
    items: [
      { title: 'JSONPath 提取', body: '读取 usage.total_tokens 或供应商自定义嵌套字段。', status: '已实现' },
      { title: 'Header 来源', body: '从响应 Header 中获取 Token、计费单位或请求成本。', status: '已设计' },
      { title: 'SSE 事件过滤', body: '按 event 名称匹配后提取增量或最终 usage payload。', status: '已设计' },
      { title: 'Java 扩展', body: '复杂供应商可实现 UsageExtractor 自定义拦截逻辑。', status: '已实现' }
    ]
  },
  {
    key: 'invocation-logs',
    label: '调用日志',
    title: '调用日志',
    description: '查看请求、路由、延迟、Token、错误和供应商响应摘要。',
    action: '刷新日志',
    phase: '观测',
    icon: 'logs',
    items: [
      { title: '审计轨迹', body: '记录用户、密钥、模型、供应商、状态和请求 ID。', status: '已设计' },
      { title: '延迟拆分', body: '区分网关处理耗时、供应商响应耗时和流式首包时间。', status: '待实现' },
      { title: 'Token 归档', body: '保存 prompt、completion、total token 与抽取来源。', status: '已设计' },
      { title: '错误分析', body: '标准化错误类型，同时保留供应商原始错误摘要。', status: '待实现' }
    ]
  }
];

function App() {
  const [activeKey, setActiveKey] = useState<SectionKey>('dashboard');
  const [activeDialog, setActiveDialog] = useState<Section | null>(null);
  const [activeProviderTest, setActiveProviderTest] = useState<ProviderRow | null>(null);
  const [activeApiKeySecret, setActiveApiKeySecret] = useState<ApiKeySecret | null>(null);
  const [notice, setNotice] = useState('');
  const [dashboard, setDashboard] = useState<DashboardData>(emptyDashboard);
  const [moduleData, setModuleData] = useState<ModuleData>(null);
  const [rbacOverview, setRbacOverview] = useState<RbacOverview | null>(null);
  const [rbacLoading, setRbacLoading] = useState(false);
  const [rbacError, setRbacError] = useState('');
  const [showRbacOverview, setShowRbacOverview] = useState(false);
  const [currentUser, setCurrentUser] = useState<CurrentUser | null>(null);
  const [loading, setLoading] = useState(true);
  const [moduleLoading, setModuleLoading] = useState(false);
  const [error, setError] = useState('');
  const activeSection = useMemo(
    () => sections.find((section) => section.key === activeKey) ?? sections[0],
    [activeKey]
  );

  async function loadDashboard() {
    setLoading(true);
    setError('');
    try {
      setDashboard(await fetchJson<DashboardData>('/api/admin/console/dashboard'));
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : '控制台数据加载失败');
    } finally {
      setLoading(false);
    }
  }

  async function loadCurrentUser() {
    try {
      setCurrentUser(await fetchJson<CurrentUser>('/api/admin/me'));
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : '当前用户加载失败');
    }
  }

  async function loadModuleData(key: SectionKey) {
    if (key === 'dashboard') {
      setModuleData(null);
      return;
    }

    const endpointByKey: Partial<Record<SectionKey, string>> = {
      users: '/api/admin/users',
      providers: '/api/admin/providers',
      models: '/api/admin/models',
      'api-keys': '/api/admin/api-keys',
      'request-rules': '/api/admin/request-rules',
      'response-rules': '/api/admin/rules/summary',
      'usage-extraction': '/api/admin/rules/summary',
      'invocation-logs': '/api/admin/invocation-logs'
    };

    setModuleLoading(true);
    setError('');
    try {
      setModuleData(await fetchJson<ModuleData>(endpointByKey[key] ?? '/api/admin/console/dashboard'));
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : '模块数据加载失败');
    } finally {
      setModuleLoading(false);
    }
  }

  async function loadRbacOverview() {
    setRbacLoading(true);
    setRbacError('');
    setShowRbacOverview(true);
    try {
      setRbacOverview(await fetchJson<RbacOverview>('/api/admin/rbac'));
    } catch (caught) {
      setRbacError(caught instanceof Error ? caught.message : 'RBAC 数据加载失败');
    } finally {
      setRbacLoading(false);
    }
  }

  async function viewApiKeySecret(apiKey: ApiKeyRow) {
    setError('');
    try {
      setActiveApiKeySecret(await fetchJson<ApiKeySecret>(`/api/admin/api-keys/${apiKey.id}/secret`));
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : 'API Key 查看失败');
    }
  }

  useEffect(() => {
    void loadCurrentUser();
    void loadDashboard();
  }, []);

  useEffect(() => {
    void loadModuleData(activeKey);
    if (activeKey !== 'users') {
      setShowRbacOverview(false);
      setRbacError('');
    }
  }, [activeKey]);

  return (
    <main className="app-shell">
      <Sidebar activeKey={activeKey} currentUser={currentUser} onSelect={setActiveKey} />
      <section className="workspace">
        <Topbar
          canCreate={canCreateInSection(activeSection.key, currentUser)}
          currentUser={currentUser}
          section={activeSection}
          onAction={() => setActiveDialog(activeSection)}
        />
        {notice && <div className="notice-bar">{notice}</div>}
        {error && <div className="error-bar">{error}</div>}
        {activeSection.key === 'dashboard' ? (
          <Dashboard data={dashboard} loading={loading} />
        ) : (
          <ModuleWorkbench
            data={moduleData}
            loading={moduleLoading}
            rbacError={rbacError}
            rbacLoading={rbacLoading}
            rbacOverview={rbacOverview}
            section={activeSection}
            showRbacOverview={showRbacOverview}
            onLoadRbac={loadRbacOverview}
            onTestProvider={setActiveProviderTest}
            onViewApiKey={viewApiKeySecret}
          />
        )}
      </section>
      {activeDialog && (
        <ActionDialog
          section={activeDialog}
          onClose={() => setActiveDialog(null)}
          onSubmit={async (payload) => {
            if (activeDialog.key === 'users') {
              await fetchJson<UserRow>('/api/admin/users', {
                method: 'POST',
                body: JSON.stringify(payload)
              });
            } else if (activeDialog.key === 'api-keys') {
              setActiveApiKeySecret(await fetchJson<ApiKeySecret>('/api/admin/api-keys', {
                method: 'POST',
                body: JSON.stringify(payload)
              }));
            } else if (activeDialog.key === 'providers') {
              await fetchJson<ProviderRow>('/api/admin/providers', {
                method: 'POST',
                body: JSON.stringify(payload)
              });
            } else if (activeDialog.key === 'request-rules') {
              await fetchJson<RequestRuleRow>('/api/admin/request-rules', {
                method: 'POST',
                body: JSON.stringify(payload)
              });
            } else {
              await fetchJson<ModelRow>('/api/admin/models', {
                method: 'POST',
                body: JSON.stringify(payload)
              });
            }
            setActiveDialog(null);
            setNotice(
              activeDialog.key === 'users'
                ? '用户已创建并绑定角色。'
                : activeDialog.key === 'api-keys'
                  ? 'API Key 已创建，可重复查看完整 JWT。'
                : activeDialog.key === 'providers'
                ? '供应商配置已保存到后端数据库。'
                : activeDialog.key === 'request-rules'
                  ? '请求整形规则已保存到后端数据库。'
                  : '模型配置已保存到后端数据库。'
            );
            await loadDashboard();
            await loadModuleData(activeKey);
          }}
        />
      )}
      {activeProviderTest && (
        <ProviderTestDialog
          provider={activeProviderTest}
          onClose={() => setActiveProviderTest(null)}
        />
      )}
      {activeApiKeySecret && (
        <ApiKeySecretDialog
          secret={activeApiKeySecret}
          onClose={() => setActiveApiKeySecret(null)}
        />
      )}
    </main>
  );
}

function Sidebar({
  activeKey,
  currentUser,
  onSelect
}: {
  activeKey: SectionKey;
  currentUser: CurrentUser | null;
  onSelect: (key: SectionKey) => void;
}) {
  const admin = Boolean(currentUser?.admin);

  return (
    <aside className="sidebar">
      <div className="brand">
        <span className="brand-mark">模</span>
        <div>
          <strong>模型中枢</strong>
          <small>LLM Control Plane</small>
        </div>
      </div>

      <nav className="nav-list" aria-label="主导航">
        {sections.map((section) => (
          <button
            aria-pressed={section.key === activeKey}
            className={section.key === activeKey ? 'nav-item active' : 'nav-item'}
            key={section.key}
            onClick={() => onSelect(section.key)}
            type="button"
          >
            <Icon name={section.icon} />
            <span>{section.label}</span>
          </button>
        ))}
      </nav>

      <div className="sidebar-card">
        <span>{admin ? 'Admin 工作区' : 'User 工作区'}</span>
        <strong>{admin ? '权限已提升' : '最小权限'}</strong>
        <p>{admin ? '可管理用户、模型、规则与供应商凭证。' : '仅可查看和管理自己创建的供应商与模型。'}</p>
      </div>
    </aside>
  );
}

function Topbar({
  canCreate,
  currentUser,
  section,
  onAction
}: {
  canCreate: boolean;
  currentUser: CurrentUser | null;
  section: Section;
  onAction: () => void;
}) {
  const username = currentUser?.username ?? 'user';
  const roleLabel = currentUser?.roles?.[0] ?? 'USER';

  return (
    <header className="topbar">
      <div>
        <h1>{section.title}</h1>
        <p>{section.description}</p>
      </div>
      <div className="topbar-actions">
        <button aria-label="通知" className="icon-action" type="button">
          <Icon name="logs" />
        </button>
        <button aria-label="帮助" className="icon-action" type="button">
          ?
        </button>
        <div className="account-chip">
          <span>{username.slice(0, 1).toUpperCase()}</span>
          <strong>{username}</strong>
          <em>{roleLabel}</em>
        </div>
        {canCreate && (
          <button className="primary-action" onClick={onAction} type="button">
            <Icon name="plus" />
            {section.action}
          </button>
        )}
      </div>
    </header>
  );
}

function ActionDialog({
  section,
  onClose,
  onSubmit
}: {
  section: Section;
  onClose: () => void;
  onSubmit: (payload: CreateActionPayload) => Promise<void>;
}) {
  const isModelAction = section.key === 'dashboard' || section.key === 'models';
  const isProviderAction = section.key === 'providers';
  const isRequestRuleAction = section.key === 'request-rules';
  const isUserAction = section.key === 'users';
  const isApiKeyAction = section.key === 'api-keys';
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState('');

  return (
    <div className="dialog-backdrop" role="presentation">
      <section aria-labelledby="action-dialog-title" className="dialog" role="dialog" aria-modal="true">
        <div className="dialog-header">
          <div>
            <h2 id="action-dialog-title">{section.action}</h2>
            <p>
              {isModelAction
                ? '配置客户端可见模型、供应商协议与默认状态。'
                : isProviderAction
                  ? '登记供应商协议、地址、凭证与启用状态。'
                  : isUserAction
                    ? '创建用户并绑定平台角色。'
                    : isApiKeyAction
                      ? '创建可重复查看的 JWT API Key。'
                    : '为已有模型添加调用前参数转换规则。'}
            </p>
          </div>
          <button aria-label="关闭弹窗" className="dialog-close" onClick={onClose} type="button">
            ×
          </button>
        </div>

        <form
          className="dialog-form"
          onSubmit={async (event) => {
            event.preventDefault();
            if (!isModelAction && !isProviderAction && !isRequestRuleAction && !isUserAction && !isApiKeyAction) {
              setSubmitError('当前模块暂未开放创建接口。');
              return;
            }

            const form = new FormData(event.currentTarget);
            let payload: CreateActionPayload;
            if (isUserAction) {
              payload = {
                username: String(form.get('username') ?? ''),
                displayName: String(form.get('displayName') ?? ''),
                email: String(form.get('email') ?? ''),
                password: String(form.get('password') ?? ''),
                roleCode: String(form.get('roleCode') ?? 'USER'),
                status: String(form.get('status') ?? 'ENABLED')
              };
            } else if (isApiKeyAction) {
              payload = {
                name: String(form.get('name') ?? ''),
                modelCodes: String(form.get('modelCodes') ?? '')
                  .split(',')
                  .map((value) => value.trim())
                  .filter(Boolean),
                expiresAt: String(form.get('expiresAt') ?? ''),
                status: String(form.get('status') ?? 'ENABLED')
              };
            } else if (isProviderAction) {
              payload = {
                name: String(form.get('name') ?? ''),
                providerType: String(form.get('providerType') ?? ''),
                endpoint: String(form.get('endpoint') ?? ''),
                providerSecret: String(form.get('providerSecret') ?? ''),
                status: String(form.get('status') ?? 'ENABLED')
              };
            } else if (isRequestRuleAction) {
              payload = {
                modelCode: String(form.get('modelCode') ?? ''),
                protocolType: String(form.get('protocolType') ?? ''),
                name: String(form.get('name') ?? ''),
                targetPath: String(form.get('targetPath') ?? ''),
                operation: String(form.get('operation') ?? ''),
                valueJson: String(form.get('valueJson') ?? ''),
                priority: Number(form.get('priority') ?? 100),
                enabled: form.get('enabled') === 'on'
              };
            } else {
              payload = {
                modelCode: String(form.get('modelCode') ?? ''),
                displayName: String(form.get('displayName') ?? ''),
                providerName: String(form.get('providerName') ?? ''),
                providerType: String(form.get('providerType') ?? ''),
                endpoint: String(form.get('endpoint') ?? ''),
                providerSecret: String(form.get('providerSecret') ?? ''),
                providerModelCode: String(form.get('providerModelCode') ?? ''),
                protocolType: String(form.get('protocolType') ?? ''),
                supportStream: form.get('supportStream') === 'on'
              };
            }

            setSubmitting(true);
            setSubmitError('');
            try {
              await onSubmit(payload);
            } catch (caught) {
              setSubmitError(caught instanceof Error ? caught.message : '保存失败');
            } finally {
              setSubmitting(false);
            }
          }}
        >
          {isModelAction ? (
            <>
              <label>
                <span>模型编码</span>
                <input defaultValue="qwen-plus-prod" name="modelCode" />
              </label>
              <label>
                <span>展示名称</span>
                <input defaultValue="千问 Plus 生产模型" name="displayName" />
              </label>
              <label>
                <span>供应商</span>
                <input defaultValue="千问" name="providerName" />
              </label>
              <label>
                <span>供应商类型</span>
                <input defaultValue="QWEN" name="providerType" />
              </label>
              <label>
                <span>协议类型</span>
                <select defaultValue="OPENAI_CHAT" name="protocolType">
                  <option value="OPENAI_CHAT">OpenAI Chat</option>
                  <option value="OPENAI_RESPONSES">OpenAI Responses</option>
                  <option value="ANTHROPIC_MESSAGES">Anthropic Messages</option>
                  <option value="CUSTOM_HTTP">Custom HTTP</option>
                </select>
              </label>
              <label>
                <span>上游模型名</span>
                <input defaultValue="qwen-plus" name="providerModelCode" />
              </label>
              <label className="dialog-wide">
                <span>Endpoint</span>
                <input defaultValue="https://dashscope.aliyuncs.com/compatible-mode/v1" name="endpoint" />
              </label>
              <label className="dialog-wide">
                <span>供应商 API Key</span>
                <input name="providerSecret" placeholder="可选，后端会保存到供应商凭证字段" type="password" />
              </label>
              <label className="checkbox-field">
                <input defaultChecked name="supportStream" type="checkbox" />
                <span>支持流式调用</span>
              </label>
            </>
          ) : isUserAction ? (
            <>
              <label>
                <span>用户名</span>
                <input autoComplete="off" defaultValue="operator" name="username" />
              </label>
              <label>
                <span>显示名</span>
                <input defaultValue="Operator" name="displayName" />
              </label>
              <label className="dialog-wide">
                <span>邮箱</span>
                <input name="email" placeholder="operator@example.com" type="email" />
              </label>
              <label>
                <span>初始密码</span>
                <input autoComplete="new-password" defaultValue="ChangeMe123!" name="password" type="password" />
              </label>
              <label>
                <span>角色</span>
                <select defaultValue="USER" name="roleCode">
                  <option value="USER">普通用户</option>
                  <option value="ADMIN">管理员</option>
                </select>
              </label>
              <label>
                <span>状态</span>
                <select defaultValue="ENABLED" name="status">
                  <option value="ENABLED">启用</option>
                  <option value="DISABLED">停用</option>
                </select>
              </label>
            </>
          ) : isApiKeyAction ? (
            <>
              <label>
                <span>Key 名称</span>
                <input defaultValue="默认调用 Key" name="name" />
              </label>
              <label>
                <span>状态</span>
                <select defaultValue="ENABLED" name="status">
                  <option value="ENABLED">启用</option>
                  <option value="DISABLED">停用</option>
                </select>
              </label>
              <label className="dialog-wide">
                <span>模型范围</span>
                <input name="modelCodes" placeholder="多个模型用英文逗号分隔，如 qwen-plus-prod,gpt-test" />
              </label>
              <label className="dialog-wide">
                <span>过期时间</span>
                <input name="expiresAt" placeholder="可选，如 2030-01-01T00:00:00Z" />
              </label>
            </>
          ) : isProviderAction ? (
            <>
              <label>
                <span>供应商名称</span>
                <input defaultValue="OpenAI" name="name" />
              </label>
              <label>
                <span>供应商类型</span>
                <select defaultValue="OPENAI" name="providerType">
                  <option value="OPENAI">OpenAI</option>
                  <option value="QWEN">千问</option>
                  <option value="ANTHROPIC">Anthropic</option>
                  <option value="CUSTOM_HTTP">Custom HTTP</option>
                </select>
              </label>
              <label className="dialog-wide">
                <span>Endpoint</span>
                <input defaultValue="https://api.openai.com/v1" name="endpoint" />
              </label>
              <label>
                <span>状态</span>
                <select defaultValue="ENABLED" name="status">
                  <option value="ENABLED">启用</option>
                  <option value="DISABLED">停用</option>
                </select>
              </label>
              <label className="dialog-wide">
                <span>供应商 API Key</span>
                <input name="providerSecret" placeholder="可选，后端会保存到供应商凭证字段" type="password" />
              </label>
            </>
          ) : isRequestRuleAction ? (
            <>
              <label>
                <span>模型编码</span>
                <input defaultValue="qwen-plus-prod" name="modelCode" />
              </label>
              <label>
                <span>规则名称</span>
                <input defaultValue="限制 temperature 范围" name="name" />
              </label>
              <label>
                <span>协议类型</span>
                <select defaultValue="OPENAI_CHAT" name="protocolType">
                  <option value="OPENAI_CHAT">OpenAI Chat</option>
                  <option value="OPENAI_RESPONSES">OpenAI Responses</option>
                  <option value="ANTHROPIC_MESSAGES">Anthropic Messages</option>
                  <option value="CUSTOM_HTTP">Custom HTTP</option>
                </select>
              </label>
              <label>
                <span>操作</span>
                <select defaultValue="CLAMP" name="operation">
                  <option value="SET">SET</option>
                  <option value="OVERRIDE">OVERRIDE</option>
                  <option value="APPEND">APPEND</option>
                  <option value="PREPEND">PREPEND</option>
                  <option value="REMOVE">REMOVE</option>
                  <option value="RENAME">RENAME</option>
                  <option value="CLAMP">CLAMP</option>
                  <option value="MASK">MASK</option>
                </select>
              </label>
              <label>
                <span>目标路径</span>
                <input defaultValue="/temperature" name="targetPath" />
              </label>
              <label>
                <span>优先级</span>
                <input defaultValue="100" min="0" name="priority" type="number" />
              </label>
              <label className="dialog-wide">
                <span>值 JSON</span>
                <textarea defaultValue={'{"min":0.1,"max":0.9}'} name="valueJson" />
              </label>
              <label className="checkbox-field">
                <input defaultChecked name="enabled" type="checkbox" />
                <span>启用规则</span>
              </label>
            </>
          ) : (
            <>
              <label>
                <span>配置名称</span>
                <input defaultValue={`${section.label}默认配置`} name="configName" />
              </label>
              <label>
                <span>生效范围</span>
                <select defaultValue="model" name="scope">
                  <option value="global">全局</option>
                  <option value="provider">供应商</option>
                  <option value="model">模型</option>
                  <option value="user">用户</option>
                </select>
              </label>
              <label className="dialog-wide">
                <span>说明</span>
                <textarea defaultValue={`用于维护${section.label}模块的基础配置。`} name="description" />
              </label>
            </>
          )}

          {submitError && <div className="dialog-error">{submitError}</div>}
          <div className="dialog-actions">
            <button className="secondary-action" disabled={submitting} onClick={onClose} type="button">
              取消
            </button>
            <button className="primary-action" disabled={submitting} type="submit">
              {submitting ? '保存中...' : '保存配置'}
            </button>
          </div>
        </form>
      </section>
    </div>
  );
}

function Dashboard({ data, loading }: { data: DashboardData; loading: boolean }) {
  const metrics = [
    { label: '今日请求', value: formatNumber(data.metrics.requestsToday), delta: '实时', tone: 'cyan' },
    { label: '成功率', value: formatPercent(data.metrics.successRate), delta: '今日', tone: 'emerald' },
    { label: '平均延迟', value: `${data.metrics.avgLatencyMs}ms`, delta: '今日', tone: 'violet' },
    { label: 'Token 用量', value: formatTokens(data.metrics.totalTokens), delta: '今日', tone: 'amber' }
  ];

  const rulePipelines = [
    { label: '请求整形', value: `${data.rules.requestRules} 条`, detail: '来自 llm_model_parameter_rule 启用规则数' },
    { label: '响应后处理', value: `${data.rules.responseRules} 条`, detail: '来自 llm_response_transform_rule 启用规则数' },
    { label: '用量提取', value: `${data.rules.usageExtractors} 个`, detail: '来自 llm_usage_extraction_rule 启用提取器数' }
  ];

  return (
    <div className="dashboard-grid">
      <section className="metric-grid" aria-label="核心指标">
        {metrics.map((metric) => (
          <MetricCard key={metric.label} {...metric} />
        ))}
      </section>

      <section className="panel route-panel">
        <PanelHeader title="模型路由健康" subtitle="按模型、供应商和协议维度监控调用状态" action="查看全部" />
        {loading ? (
          <EmptyState text="正在加载模型路由..." />
        ) : data.models.length === 0 ? (
          <EmptyState text="暂无模型数据，点击右上角新建模型创建真实记录。" />
        ) : (
          <div className="route-table">
            <div className="route-head">
              <span>模型 / 路由</span>
              <span>供应商</span>
              <span>协议</span>
              <span>上游模型</span>
              <span>状态</span>
            </div>
            {data.models.map((model) => (
              <div className="route-row" key={model.id}>
                <div>
                  <strong>{model.modelCode}</strong>
                  <span>{model.displayName}</span>
                </div>
                <span>{model.providerName}</span>
                <span>{model.protocolType}</span>
                <span>{model.providerModelCode}</span>
                <StatusBadge status={model.status} />
              </div>
            ))}
          </div>
        )}
      </section>

      <section className="panel rules-panel">
        <PanelHeader title="规则链路" subtitle="调用前后处理能力覆盖情况" action="配置规则" />
        <div className="rule-stack">
          {rulePipelines.map((rule) => (
            <article className="rule-item" key={rule.label}>
              <div>
                <span>{rule.label}</span>
                <strong>{rule.value}</strong>
              </div>
              <p>{rule.detail}</p>
            </article>
          ))}
        </div>
      </section>

      <section className="panel log-panel">
        <PanelHeader title="最近调用" subtitle="同步、异步与流式调用统一归档" action="刷新" />
        {loading ? (
          <EmptyState text="正在加载调用日志..." />
        ) : data.logs.length === 0 ? (
          <EmptyState text="暂无调用日志，真实模型调用产生后会显示在这里。" />
        ) : (
          <table>
            <thead>
              <tr>
                <th>时间</th>
                <th>模型</th>
                <th>用户</th>
                <th>Token</th>
                <th>延迟</th>
                <th>结果</th>
              </tr>
            </thead>
            <tbody>
              {data.logs.map((log) => (
                <tr key={log.id}>
                  <td>{formatTime(log.createdAt)}</td>
                  <td>{log.modelCode}</td>
                  <td>{log.username}</td>
                  <td>{formatNumber(log.totalTokens)}</td>
                  <td>{log.latencyMs}ms</td>
                  <td>
                    <StatusBadge status={log.status} />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>
    </div>
  );
}

function ModuleWorkbench({
  section,
  data,
  loading,
  rbacError,
  rbacLoading,
  rbacOverview,
  showRbacOverview,
  onLoadRbac,
  onTestProvider,
  onViewApiKey
}: {
  section: Section;
  data: ModuleData;
  loading: boolean;
  rbacError: string;
  rbacLoading: boolean;
  rbacOverview: RbacOverview | null;
  showRbacOverview: boolean;
  onLoadRbac: () => Promise<void>;
  onTestProvider: (provider: ProviderRow) => void;
  onViewApiKey: (apiKey: ApiKeyRow) => void;
}) {
  return (
    <div className="module-layout">
      <section className="panel module-summary">
        <PanelHeader
          title={`${section.label}数据`}
          subtitle="来自后端管理接口的真实数据库记录"
          action={section.key === 'users' && rbacLoading ? '加载中...' : section.phase}
          onAction={section.key === 'users' ? () => void onLoadRbac() : undefined}
        />
        <ModuleDataView
          data={data}
          loading={loading}
          section={section}
          onTestProvider={onTestProvider}
          onViewApiKey={onViewApiKey}
        />
        {section.key === 'users' && showRbacOverview && (
          <RbacOverviewPanel data={rbacOverview} error={rbacError} loading={rbacLoading} />
        )}
      </section>

      <aside className="panel module-side">
        <h2>能力清单</h2>
        <p>这些能力对应后端表结构和管理接口，后续可继续扩展编辑、停用和删除动作。</p>
        <div className="config-steps">
          {section.items.map((item, index) => (
            <span key={item.title}>{String(index + 1).padStart(2, '0')} {item.title}</span>
          ))}
        </div>
      </aside>
    </div>
  );
}

function RbacOverviewPanel({ data, error, loading }: { data: RbacOverview | null; error: string; loading: boolean }) {
  if (loading) {
    return <EmptyState text="正在加载 RBAC 数据..." />;
  }

  if (error) {
    return <div className="dialog-error">{error}</div>;
  }

  if (!data) {
    return null;
  }

  return (
    <section className="rbac-panel" aria-label="RBAC 概览">
      <div className="rbac-metrics">
        <article>
          <span>角色数</span>
          <strong>{data.totalRoles}</strong>
        </article>
        <article>
          <span>用户角色绑定</span>
          <strong>{data.totalAssignments}</strong>
        </article>
      </div>
      <div className="scope-list">
        {data.roles.map((role) => (
          <article className="scope-item rbac-role-card" key={role.id}>
            <div>
              <h3>{role.name}</h3>
              <StatusBadge status={role.code} />
            </div>
            <p>{role.userCount} 个用户已绑定该角色。</p>
          </article>
        ))}
      </div>
    </section>
  );
}

function ModuleDataView({
  section,
  data,
  loading,
  onTestProvider,
  onViewApiKey
}: {
  section: Section;
  data: ModuleData;
  loading: boolean;
  onTestProvider: (provider: ProviderRow) => void;
  onViewApiKey: (apiKey: ApiKeyRow) => void;
}) {
  if (loading) {
    return <EmptyState text="正在加载后端数据..." />;
  }

  if (section.key === 'request-rules') {
    if (!Array.isArray(data) || data.length === 0) {
      return <EmptyState text="暂无请求整形规则。请先创建模型，再新增规则。" />;
    }

    return (
      <DataTable
        columns={['规则名称', '模型', '协议', '路径', '操作', '优先级', '状态']}
        rows={(data as RequestRuleRow[]).map((rule) => [
          rule.name,
          rule.modelCode,
          rule.protocolType,
          rule.targetPath,
          rule.operation,
          String(rule.priority),
          rule.enabled ? '启用' : '停用'
        ])}
      />
    );
  }

  if (section.key === 'response-rules' || section.key === 'usage-extraction') {
    const rules = data as RuleSummary | null;
    return (
      <div className="scope-list">
        <article className="scope-item">
          <div>
            <h3>请求整形规则</h3>
            <StatusBadge status={`${rules?.requestRules ?? 0} 条`} />
          </div>
          <p>读取 llm_model_parameter_rule 中 enabled=true 的真实记录数。</p>
        </article>
        <article className="scope-item">
          <div>
            <h3>响应后处理规则</h3>
            <StatusBadge status={`${rules?.responseRules ?? 0} 条`} />
          </div>
          <p>读取 llm_response_transform_rule 中 enabled=true 的真实记录数。</p>
        </article>
        <article className="scope-item">
          <div>
            <h3>用量提取器</h3>
            <StatusBadge status={`${rules?.usageExtractors ?? 0} 个`} />
          </div>
          <p>读取 llm_usage_extraction_rule 中 enabled=true 的真实记录数。</p>
        </article>
      </div>
    );
  }

  if (!Array.isArray(data) || data.length === 0) {
    return <EmptyState text={`暂无${section.label}数据。`} />;
  }

  if (section.key === 'users') {
    return (
      <DataTable
        columns={['用户名', '显示名', '邮箱', '状态', 'Root', '创建时间']}
        rows={(data as UserRow[]).map((user) => [
          user.username,
          user.displayName || '-',
          user.email || '-',
          user.status,
          user.root ? '是' : '否',
          formatTime(user.createdAt)
        ])}
      />
    );
  }

  if (section.key === 'providers') {
    return (
      <DataTable
        columns={['供应商', '类型', 'Endpoint', '创建人', '状态', '创建时间', '操作']}
        rows={(data as ProviderRow[]).map((provider) => [
          provider.name,
          provider.providerType,
          provider.endpoint,
          provider.ownerUsername,
          provider.status,
          formatTime(provider.createdAt),
          <button className="table-action" onClick={() => onTestProvider(provider)} type="button">
            <Icon name="request" />
            测试
          </button>
        ])}
      />
    );
  }

  if (section.key === 'models') {
    return (
      <DataTable
        columns={['模型编码', '展示名', '供应商', '创建人', '协议', '上游模型', '状态']}
        rows={(data as ModelRow[]).map((model) => [
          model.modelCode,
          model.displayName,
          model.providerName,
          model.ownerUsername,
          model.protocolType,
          model.providerModelCode,
          model.status
        ])}
      />
    );
  }

  if (section.key === 'api-keys') {
    return (
      <DataTable
        columns={['名称', '前缀', '所属用户', '状态', '过期时间', '创建时间', '操作']}
        rows={(data as ApiKeyRow[]).map((apiKey) => [
          apiKey.name,
          apiKey.keyPrefix,
          apiKey.ownerUsername,
          apiKey.status,
          apiKey.expiresAt ? formatTime(apiKey.expiresAt) : '长期',
          formatTime(apiKey.createdAt),
          <button className="table-action" onClick={() => onViewApiKey(apiKey)} type="button">
            <Icon name="key" />
            查看
          </button>
        ])}
      />
    );
  }

  return (
    <DataTable
      columns={['时间', '请求 ID', '模型', '用户', 'Token', '延迟', '状态']}
      rows={(data as InvocationLogRow[]).map((log) => [
        formatTime(log.createdAt),
        log.requestId,
        log.modelCode,
        log.username,
        formatNumber(log.totalTokens),
        `${log.latencyMs}ms`,
        log.status
      ])}
    />
  );
}

function DataTable({ columns, rows }: { columns: string[]; rows: React.ReactNode[][] }) {
  return (
    <div className="data-table-wrap">
      <table>
        <thead>
          <tr>
            {columns.map((column) => (
              <th key={column}>{column}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((row, rowIndex) => (
            <tr key={rowIndex}>
              {row.map((cell, cellIndex) => (
                <td key={cellIndex}>{cell}</td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function ProviderTestDialog({ provider, onClose }: { provider: ProviderRow; onClose: () => void }) {
  const [models, setModels] = useState<ModelOptionRow[]>([]);
  const [selectedModelId, setSelectedModelId] = useState('');
  const [rawRequestJson, setRawRequestJson] = useState('{}');
  const [loadingModels, setLoadingModels] = useState(true);
  const [testing, setTesting] = useState(false);
  const [error, setError] = useState('');
  const [result, setResult] = useState<ProviderTestResponse | null>(null);

  useEffect(() => {
    let cancelled = false;

    async function loadModels() {
      setLoadingModels(true);
      setError('');
      setResult(null);
      try {
        const rows = await fetchJson<ModelOptionRow[]>(`/api/admin/providers/${provider.id}/models`);
        if (cancelled) {
          return;
        }
        setModels(rows);
        setSelectedModelId(rows[0]?.id ? String(rows[0].id) : '');
        setRawRequestJson(defaultProviderTestJson(rows[0]));
      } catch (caught) {
        if (!cancelled) {
          setError(caught instanceof Error ? caught.message : '模型列表加载失败');
        }
      } finally {
        if (!cancelled) {
          setLoadingModels(false);
        }
      }
    }

    void loadModels();
    return () => {
      cancelled = true;
    };
  }, [provider.id]);

  async function submitTest(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!selectedModelId) {
      setError('请先选择一个已绑定到该供应商的模型。');
      return;
    }
    try {
      JSON.parse(rawRequestJson);
    } catch {
      setError('原始请求 JSON 格式不正确。');
      return;
    }

    setTesting(true);
    setError('');
    setResult(null);
    try {
      setResult(await fetchJson<ProviderTestResponse>(`/api/admin/providers/${provider.id}/test`, {
        method: 'POST',
        body: JSON.stringify({
          modelId: Number(selectedModelId),
          rawRequestJson
        })
      }));
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : '供应商测试失败');
    } finally {
      setTesting(false);
    }
  }

  function formatRawRequestJson() {
    try {
      setRawRequestJson(JSON.stringify(JSON.parse(rawRequestJson), null, 2));
      setError('');
    } catch {
      setError('原始请求 JSON 格式不正确，无法格式化。');
    }
  }

  return (
    <div className="dialog-backdrop" role="presentation">
      <section aria-labelledby="provider-test-title" className="dialog" role="dialog" aria-modal="true">
        <div className="dialog-header">
          <div>
            <h2 id="provider-test-title">测试供应商</h2>
            <p>{provider.name} · {provider.providerType} · {provider.endpoint}</p>
          </div>
          <button aria-label="关闭弹窗" className="dialog-close" onClick={onClose} type="button">
            ×
          </button>
        </div>

        <form className="dialog-form" onSubmit={submitTest}>
          {loadingModels ? (
            <div className="dialog-wide">
              <EmptyState text="正在加载该供应商绑定的模型..." />
            </div>
          ) : models.length === 0 ? (
            <div className="dialog-wide">
              <EmptyState text="该供应商还没有绑定模型，请先在模型广场发布模型。" />
            </div>
          ) : (
            <>
              <label className="dialog-wide">
                <span>测试模型</span>
                <select
                  value={selectedModelId}
                  onChange={(event) => {
                    const nextModelId = event.target.value;
                    setSelectedModelId(nextModelId);
                    setRawRequestJson(defaultProviderTestJson(models.find((model) => String(model.id) === nextModelId)));
                    setResult(null);
                  }}
                >
                  {models.map((model) => (
                    <option key={model.id} value={model.id}>
                      {model.modelCode} / {model.providerModelCode} / {model.protocolType}
                    </option>
                  ))}
                </select>
              </label>
              <div className="dialog-wide json-editor-field">
                <div className="json-label-row">
                  <label htmlFor="provider-test-raw-json">原始请求 JSON</label>
                  <button className="inline-tool-button" onClick={formatRawRequestJson} type="button">
                    格式化 JSON
                  </button>
                </div>
                <textarea
                  className="json-editor"
                  id="provider-test-raw-json"
                  value={rawRequestJson}
                  onChange={(event) => setRawRequestJson(event.target.value)}
                />
              </div>
            </>
          )}

          {error && <div className="dialog-error">{error}</div>}
          {result && (
            <div className={result.success ? 'test-result success' : 'test-result failed'}>
              <div>
                <h3>{result.success ? '连通成功' : '连通失败'}</h3>
                <StatusBadge status={result.success ? 'SUCCESS' : 'FAILED'} />
              </div>
              <dl>
                <div>
                  <dt>阶段</dt>
                  <dd>{result.stage}</dd>
                </div>
                <div>
                  <dt>HTTP</dt>
                  <dd>{result.httpStatus ?? '-'}</dd>
                </div>
                <div>
                  <dt>耗时</dt>
                  <dd>{result.latencyMs}ms</dd>
                </div>
                <div>
                  <dt>上游模型</dt>
                  <dd>{result.providerModelCode ?? '-'}</dd>
                </div>
              </dl>
              <p>{result.message}{result.errorCode ? ` · ${result.errorCode}` : ''}</p>
              {result.responsePreview && <pre>{result.responsePreview}</pre>}
            </div>
          )}

          <div className="dialog-actions">
            <button className="secondary-action" disabled={testing} onClick={onClose} type="button">
              关闭
            </button>
            <button className="primary-action" disabled={testing || loadingModels || models.length === 0} type="submit">
              {testing ? '测试中...' : '开始测试'}
            </button>
          </div>
        </form>
      </section>
    </div>
  );
}

function ApiKeySecretDialog({ secret, onClose }: { secret: ApiKeySecret; onClose: () => void }) {
  return (
    <div className="dialog-backdrop" role="presentation">
      <section aria-labelledby="api-key-secret-title" className="dialog" role="dialog" aria-modal="true">
        <div className="dialog-header">
          <div>
            <h2 id="api-key-secret-title">API Key JWT</h2>
            <p>{secret.name} · {secret.keyPrefix} · {secret.status}</p>
          </div>
          <button aria-label="关闭弹窗" className="dialog-close" onClick={onClose} type="button">
            ×
          </button>
        </div>
        <div className="dialog-form">
          <label className="dialog-wide">
            <span>授权模型</span>
            <input readOnly value={secret.modelCodes.length === 0 ? '未限制模型范围' : secret.modelCodes.join(', ')} />
          </label>
          <label className="dialog-wide">
            <span>过期时间</span>
            <input readOnly value={secret.expiresAt ? formatTime(secret.expiresAt) : '长期'} />
          </label>
          <label className="dialog-wide">
            <span>完整 JWT</span>
            <textarea className="json-editor" readOnly value={secret.token} />
          </label>
          <div className="dialog-actions">
            <button className="secondary-action" onClick={onClose} type="button">
              关闭
            </button>
          </div>
        </div>
      </section>
    </div>
  );
}

function EmptyState({ text }: { text: string }) {
  return <div className="empty-state">{text}</div>;
}

function MetricCard({ label, value, delta, tone }: { label: string; value: string; delta: string; tone: string }) {
  return (
    <article className={`metric tone-${tone}`}>
      <span>{label}</span>
      <strong>{value}</strong>
      <em>{delta}</em>
    </article>
  );
}

function PanelHeader({ title, subtitle, action, onAction }: { title: string; subtitle: string; action: string; onAction?: () => void }) {
  return (
    <div className="panel-header">
      <div>
        <h2>{title}</h2>
        <p>{subtitle}</p>
      </div>
      <button onClick={onAction} type="button">
        {action}
        <Icon name="arrow" />
      </button>
    </div>
  );
}

function StatusBadge({ status }: { status: string }) {
  const labelByStatus: Record<string, string> = {
    ENABLED: '启用',
    DISABLED: '停用',
    SUCCESS: '成功',
    FAILED: '失败',
    HEALTHY: '健康'
  };
  const label = labelByStatus[status] ?? status;
  const className = status === '健康' || status === '成功' || status === '运行中' || status === '已启用' || status === 'ENABLED' || status === 'SUCCESS' || status.endsWith('条') || status.endsWith('个')
    ? 'status good'
    : status === '观察' || status === '校验中'
      ? 'status warn'
      : 'status neutral';

  return <span className={className}>{label}</span>;
}

function Icon({ name }: { name: IconName }) {
  const paths: Record<IconName, string> = {
    home: 'M4 10.5 12 4l8 6.5V20a1 1 0 0 1-1 1h-5v-6h-4v6H5a1 1 0 0 1-1-1v-9.5Z',
    users: 'M16 20v-1.5A3.5 3.5 0 0 0 12.5 15h-5A3.5 3.5 0 0 0 4 18.5V20m12.5-5a3 3 0 0 1 3 3v2M10 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8Zm7-1a3 3 0 1 0 0-6',
    provider: 'M5 5h14v5H5V5Zm0 9h14v5H5v-5Zm3-6h.01M8 17h.01',
    model: 'M12 3 4 7v10l8 4 8-4V7l-8-4Zm0 8 8-4M12 11 4 7m8 4v10',
    key: 'M15 7a4 4 0 1 1-1.2 2.86L4 19.66V16h3v-3h3.65A4 4 0 0 1 15 7Z',
    request: 'M4 7h11m-4-4 4 4-4 4M20 17H9m4-4-4 4 4 4',
    response: 'M5 5h14v14H5V5Zm4 4h6M9 13h4',
    usage: 'M5 19V9m7 10V5m7 14v-7',
    logs: 'M6 5h12M6 10h12M6 15h8M6 20h5',
    plus: 'M12 5v14M5 12h14',
    arrow: 'M5 12h14m-6-6 6 6-6 6'
  };

  return (
    <svg aria-hidden="true" className="icon" viewBox="0 0 24 24">
      <path d={paths[name]} />
    </svg>
  );
}

createRoot(document.getElementById('root')!).render(
  <React.StrictMode>
    <App />
  </React.StrictMode>
);
