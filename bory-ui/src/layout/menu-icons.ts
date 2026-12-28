import {
  Activity,
  ArrowLeftRight,
  ArrowUpDown,
  Award,
  BadgeCheck,
  Bell,
  BookOpen,
  Boxes,
  Briefcase,
  Bug,
  Building2,
  Calendar,
  CalendarClock,
  CalendarRange,
  ChartColumn,
  CheckCheck,
  ClipboardList,
  Clock,
  Code2,
  Database,
  Download,
  Eye,
  FileCode2,
  FileSignature,
  FileText,
  GitBranch,
  GitCompare,
  GraduationCap,
  Handshake,
  Hash,
  History,
  IdCard,
  Layers,
  LayoutDashboard,
  LayoutGrid,
  Link2,
  List,
  Lock,
  LogIn,
  Map as MapIcon,
  Network,
  Paperclip,
  Pencil,
  PencilLine,
  Printer,
  Search,
  Server,
  Settings,
  ShoppingCart,
  SlidersHorizontal,
  Smartphone,
  SquareCheckBig,
  Star,
  Table2,
  Tags,
  TrendingUp,
  TriangleAlert,
  Upload,
  UserCheck,
  UserRound,
  Users,
  Wallet,
  Wifi,
  Wrench,
  type LucideIcon
} from 'lucide-vue-next'

export const MENU_ICON_MAP: Record<string, LucideIcon> = {
  hr: IdCard,
  org: Building2,
  rank: Layers,
  post: Briefcase,
  headcount: Network,
  employee: Users,
  jobCategory: Tags,
  employment: UserCheck,
  job: BadgeCheck,
  assignment: History,
  jobGrade: SlidersHorizontal,
  change: ArrowLeftRight,
  contract: FileSignature,
  skill: Award,
  attachment: Paperclip,
  team: Wrench,
  seq: Hash,
  extension: FileText,
  more: LayoutGrid
}

export const TOP_MENU_ICON_MAP: Record<string, LucideIcon> = {
  customer: UserCheck,
  crm: Handshake,
  hrm: IdCard,
  more: LayoutGrid
}

const TOP_MENU_ICON_KEY_BY_PATH: Record<string, string> = {
  '/customer': 'customer',
  '/crm': 'crm',
  '/hrm': 'hrm'
}

const TOP_MENU_ICON_KEY_BY_LABEL: Record<string, string> = {
  客户管理: 'customer',
  客户关系: 'crm',
  CRM客户关系管理: 'crm',
  人事管理: 'hrm',
  更多: 'more'
}

const MENU_ICON_KEY_BY_PATH: Record<string, string> = {
  '/hrm': 'hr',
  '/hrm/organization': 'org',
  '/hrm/job-level': 'rank',
  '/hrm/position': 'post',
  '/hrm/org-position': 'headcount',
  '/hrm/employee': 'employee',
  '/hrm/job-category': 'jobCategory',
  '/hrm/employment': 'employment',
  '/hrm/job': 'job',
  '/hrm/assignment': 'assignment',
  '/hrm/job-grade': 'jobGrade',
  '/hrm/change': 'change',
  '/hrm/contract': 'contract',
  '/hrm/skill': 'skill',
  '/hrm/attachment': 'attachment',
  '/hrm/team-assignment': 'team',
  '/hrm/no-sequence': 'seq',
  '/hrm/extension': 'extension'
}

const MENU_ICON_KEY_BY_TITLE: Record<string, string> = {
  人事管理: 'hr',
  组织架构: 'org',
  职级管理: 'rank',
  岗位管理: 'post',
  组织编制: 'headcount',
  员工管理: 'employee',
  职务类别: 'jobCategory',
  用工关系: 'employment',
  职务管理: 'job',
  任职记录: 'assignment',
  职等管理: 'jobGrade',
  人事异动: 'change',
  合同管理: 'contract',
  技能资格: 'skill',
  员工附件: 'attachment',
  班组分配: 'team',
  工号序列: 'seq',
  扩展资料: 'extension'
}

const LEGACY_ICON_COMPONENTS: Record<string, LucideIcon> = {
  bell: Bell,
  bug: Bug,
  build: Layers,
  cascader: GitBranch,
  chart: ChartColumn,
  checkbox: SquareCheckBig,
  checked: CheckCheck,
  clipboard: ClipboardList,
  code: Code2,
  compare: GitCompare,
  component: Boxes,
  dashboard: LayoutDashboard,
  date: Calendar,
  'date-range': CalendarRange,
  dict: BookOpen,
  document: FileText,
  documentation: FileText,
  download: Download,
  druid: Database,
  edit: Pencil,
  'edit-pen': PencilLine,
  education: GraduationCap,
  'eye-open': Eye,
  form: FileText,
  guide: MapIcon,
  job: Clock,
  link: Link2,
  list: List,
  lock: Lock,
  log: History,
  logininfor: LogIn,
  message: Bell,
  money: Wallet,
  monitor: Activity,
  nested: GitBranch,
  online: Wifi,
  people: Users,
  peoples: Users,
  phone: Smartphone,
  post: Briefcase,
  print: Printer,
  rate: TrendingUp,
  redis: Database,
  'redis-list': List,
  search: Search,
  server: Server,
  shopping: ShoppingCart,
  skill: Award,
  sort: ArrowUpDown,
  star: Star,
  swagger: FileCode2,
  swap: ArrowLeftRight,
  system: Settings,
  table: Table2,
  time: Clock,
  'time-range': CalendarClock,
  tool: Wrench,
  tree: Network,
  'tree-table': Table2,
  upload: Upload,
  user: UserRound,
  validCode: Hash,
  warning: TriangleAlert
}

function normalizeMenuPath(rawPath?: string): string {
  const trimmed = String(rawPath || '').trim()
  if (!trimmed) return ''
  let normalized = trimmed.replace(/\/+/g, '/')
  if (!normalized.startsWith('/')) {
    normalized = `/${normalized}`
  }
  if (normalized.length > 1 && normalized.endsWith('/')) {
    normalized = normalized.slice(0, -1)
  }
  return normalized
}

export function resolveMenuIcon(item: any, routePath?: string): LucideIcon | null {
  const meta = item?.meta || {}
  const pathKey = MENU_ICON_KEY_BY_PATH[normalizeMenuPath(routePath || item?.path)]
  if (pathKey) {
    return MENU_ICON_MAP[pathKey] || null
  }

  const titleKey = MENU_ICON_KEY_BY_TITLE[String(meta.title || '').trim()]
  if (titleKey) {
    return MENU_ICON_MAP[titleKey] || null
  }

  const legacyIcon = String(meta.icon || '').trim()
  return LEGACY_ICON_COMPONENTS[legacyIcon] || null
}

export function resolveTopMenuIcon(item: any): LucideIcon | null {
  const pathKey = TOP_MENU_ICON_KEY_BY_PATH[normalizeMenuPath(item?.path || item?.key)]
  if (pathKey) {
    return TOP_MENU_ICON_MAP[pathKey] || null
  }

  const label = item?.label ?? item?.title ?? item?.meta?.title
  const labelKey = TOP_MENU_ICON_KEY_BY_LABEL[String(label || '').trim()]
  return labelKey ? TOP_MENU_ICON_MAP[labelKey] || null : null
}
