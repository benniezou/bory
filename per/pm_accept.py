#!/usr/bin/env python3
# PM V1.0 上线前验收：业务流程 PM-001..PM-015 + 10 项异常 + 集成/性能
import json, subprocess, sys, time, urllib.request, urllib.error, uuid as uuidlib, os, re, shutil
from concurrent.futures import ThreadPoolExecutor

BASE = 'http://localhost:8080'
ADMIN = '1170679673971531779'
COUSER = '1170679673971531780'
CUST = '2126888882967834627'
DISABLED = '1182895450045038639'
STAMP = time.strftime('%m%d-%H%M%S')
PNAME = 'PM-ACCEPT-' + STAMP
AUDIT_UID = '2199990000000000001'
AUDIT_LOGIN = 'pm_audit_user'

results = []
def record(ok, tid, name, detail=''):
    results.append({'ok': bool(ok), 'id': tid, 'name': name, 'detail': str(detail)})
    print(('PASS' if ok else 'FAIL') + '|' + tid + '|' + name + '|' + str(detail)[:400], flush=True)

def check(tid, name, cond, detail=''):
    record(cond, tid, name, detail)

def code_of(r):
    return r.get('code') if isinstance(r, dict) else None
def msg_of(r):
    return (r.get('msg') or '') if isinstance(r, dict) else ''
def data_of(r):
    return r.get('data') if isinstance(r, dict) else None

def call(method, path, body=None, token=None, raw=None, content_type='application/json', timeout=60):
    data = None
    headers = {}
    if raw is not None:
        data = raw
        headers['Content-Type'] = content_type
    elif body is not None:
        data = json.dumps(body).encode()
        headers['Content-Type'] = 'application/json'
    if token:
        headers['Authorization'] = 'Bearer ' + token
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    t0 = time.monotonic()
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            b = r.read()
            ct = r.headers.get('Content-Type', '')
            dt = (time.monotonic() - t0) * 1000
            if 'json' in ct or b[:1] == b'{':
                try:
                    return r.status, json.loads(b), dt
                except Exception:
                    pass
            return r.status, b, dt
    except urllib.error.HTTPError as e:
        b = e.read()
        dt = (time.monotonic() - t0) * 1000
        try:
            return e.code, json.loads(b), dt
        except Exception:
            return e.code, b, dt

def expect(tid, name, r, code=200, contains=None, anyof=None):
    c = code_of(r)
    m = msg_of(r)
    ok = True
    if anyof is not None:
        ok = c in anyof
    elif code is not None:
        ok = (c == code)
    if ok and contains is not None:
        ok = contains in str(m)
    check(tid, name, ok, 'code=%s msg=%s' % (c, str(m)[:160]))
    return ok

def expect_err(tid, name, r, contains=None):
    c = code_of(r)
    m = str(msg_of(r))
    ok = c is not None and c != 200
    if ok and contains is not None:
        ok = contains in m
    check(tid, name, ok, 'code=%s msg=%s' % (c, m[:160]))
    return ok

def login(username='admin', password='admin123'):
    s, cap, _ = call('GET', '/captchaImage')
    if not isinstance(cap, dict):
        return ''
    up = cap.get('uuid')
    p = subprocess.run(['docker', 'exec', 'bory-redis', 'redis-cli', '--raw', 'get', 'captcha_codes:' + up],
                       capture_output=True, text=True)
    cd = p.stdout.strip().strip('"')
    s, r, _ = call('POST', '/login', {'username': username, 'password': password, 'code': cd, 'uuid': up})
    return r.get('token', '') if isinstance(r, dict) else ''

def upload(path, fields, filename, content, token):
    b = '----pmaccept' + uuidlib.uuid4().hex
    out = b''
    for k, v in fields.items():
        out += ('--' + b + '\r\nContent-Disposition: form-data; name="' + k + '"\r\n\r\n' + str(v) + '\r\n').encode()
    out += ('--' + b + '\r\nContent-Disposition: form-data; name="file"; filename="' + filename +
            '"\r\nContent-Type: text/plain\r\n\r\n').encode() + content + b'\r\n'
    out += ('--' + b + '--\r\n').encode()
    return call('POST', path, raw=out, token=token, content_type='multipart/form-data; boundary=' + b)

PW = subprocess.run(['docker', 'exec', 'mysql', 'printenv', 'MYSQL_ROOT_PASSWORD'],
                    capture_output=True, text=True).stdout.strip()
def sql(q):
    p = subprocess.run(['docker', 'exec', '-e', 'MYSQL_PWD=' + PW, 'mysql', 'mysql', '-N', '-B', '-e', q],
                       capture_output=True, text=True)
    if p.returncode != 0:
        print('SQL_ERR|' + p.stderr.strip()[:200], flush=True)
        return []
    return [ln.split('\t') for ln in p.stdout.strip().splitlines() if ln]

def is_bytes(x):
    return isinstance(x, (bytes, bytearray))

def main():
    t_start = time.time()
    print('TEST_PROJECT_NAME=' + PNAME, flush=True)
    tok = login()
    if not tok:
        print('LOGIN_FAILED', flush=True)
        return 1
    s, me, _ = call('GET', '/getInfo', token=tok)
    check('ENV-0', '管理员登录与鉴权', code_of(me) == 200, 'code=%s' % code_of(me))

    # ============ PM-001 创建项目 ============
    proj_body = {
        'projectName': PNAME, 'customerId': CUST, 'projectSource': 'INTERNAL', 'priority': 'NORMAL',
        'ownerUserId': ADMIN, 'planStartDate': '2026-12-09', 'planEndDate': '2027-03-31',
        'baseCurrency': 'CNY', 'description': '上线前验收脚本数据', 'projectNo': 'PRJ-SHOULD-BE-IGNORED'
    }
    s, r, _ = call('POST', '/pm/project', proj_body, token=tok)
    PID = data_of(r) if isinstance(r, dict) else None
    check('PM-001a', '创建项目返回雪花ID（JSON字符串）', code_of(r) == 200 and isinstance(PID, str) and len(PID) > 10,
          'code=%s id=%s type=%s' % (code_of(r), PID, type(PID).__name__))
    if not PID:
        return 1
    s, det, _ = call('GET', '/pm/project/' + PID, token=tok)
    proj = det.get('data') or {}
    pno = proj.get('projectNo', '')
    check('PM-001b', '项目编号按规则生成 PRJ-YYYYMM-序号', bool(re.match(r'^PRJ-\d{6}-\d+$', str(pno))), 'projectNo=' + str(pno))
    check('PM-001c', '手工传入的 projectNo 被服务端覆盖', str(pno) != 'PRJ-SHOULD-BE-IGNORED', 'projectNo=' + str(pno))
    check('PM-001d', '初始状态 DRAFT', proj.get('status') == 'DRAFT', 'status=' + str(proj.get('status')))
    s, r, _ = call('POST', '/pm/project/' + PID + '/status', {'action': 'SUBMIT'}, token=tok)
    expect('PM-001e', '提交项目启动 SUBMIT', r)
    s, det, _ = call('GET', '/pm/project/' + PID, token=tok)
    check('PM-001f', '项目状态流转为 ACTIVE', (det.get('data') or {}).get('status') == 'ACTIVE',
          'status=' + str((det.get('data') or {}).get('status')))
    s, logs, _ = call('GET', '/pm/project/' + PID + '/status-log', token=tok)
    acts = [x.get('actionCode') for x in (data_of(logs) or [])] if isinstance(logs, dict) else []
    check('PM-001g', '状态日志记录 CREATE/SUBMIT', 'CREATE' in acts and 'SUBMIT' in acts, 'actions=' + str(acts))

    # ============ PM-002 项目成员 ============
    s, r, _ = call('POST', '/pm/member', {'projectId': PID, 'userId': ADMIN, 'roleCode': 'PM', 'isPrimary': 1}, token=tok)
    expect('PM-002a', '添加项目成员', r)
    s, r, _ = call('POST', '/pm/member', {'projectId': PID, 'userId': COUSER, 'roleCode': 'PM', 'isPrimary': 0}, token=tok)
    expect('PM-002b', '添加第二名成员', r)
    s, r, _ = call('POST', '/pm/member', {'projectId': PID, 'userId': ADMIN, 'roleCode': 'PM', 'isPrimary': 0}, token=tok)
    expect_err('PM-002c', '重复成员同角色被拒绝', r, '已存在')
    s, ml, _ = call('GET', '/pm/member/project/' + PID, token=tok)
    members = data_of(ml) or []
    check('PM-002d', '成员列表人数与主成员标记正确', len(members) == 2 and sum(1 for m in members if m.get('isPrimary') == 1) == 1,
          'count=%s primary=%s' % (len(members), sum(1 for m in members if m.get('isPrimary') == 1)))

    # ============ E2 负责人/成员停用或不存在 ============
    s, r, _ = call('POST', '/pm/member', {'projectId': PID, 'userId': DISABLED, 'roleCode': 'PM'}, token=tok)
    check('E2-a', '停用用户不能被添加为项目成员', code_of(r) != 200, 'code=%s msg=%s' % (code_of(r), msg_of(r)[:120]))
    s, r, _ = call('POST', '/pm/member', {'projectId': PID, 'userId': '1', 'roleCode': 'PM'}, token=tok)
    check('E2-b', '不存在用户不能被添加为项目成员', code_of(r) != 200, 'code=%s msg=%s' % (code_of(r), msg_of(r)[:120]))

    # ============ PM-003 阶段 + PM-013 门禁 ============
    s, r, _ = call('POST', '/pm/phase', {'projectId': PID, 'phaseName': '方案设计', 'gateRequired': 1}, token=tok)
    P1 = data_of(r)
    expect('PM-003a', '创建阶段1（需评审）', r)
    s, r, _ = call('POST', '/pm/phase', {'projectId': PID, 'phaseName': '样件试制', 'gateRequired': 0}, token=tok)
    P2 = data_of(r)
    expect('PM-003b', '创建阶段2（无需评审）', r)
    s, pl, _ = call('GET', '/pm/phase/project/' + PID, token=tok)
    phases = data_of(pl) or []
    orders = [p.get('phaseOrder') for p in phases]
    check('PM-003c', '阶段顺序自动编号 1/2', orders == [1, 2], 'orders=' + str(orders))

    # E6 阶段未完成申请进入下一阶段
    s, r, _ = call('POST', '/pm/phase/' + str(P2) + '/start', token=tok)
    e6_blocked = code_of(r) != 200
    check('E6', '上一阶段未完成时不能启动下一阶段', e6_blocked,
          'code=%s msg=%s' % (code_of(r), msg_of(r)[:160]))
    s, r, _ = call('POST', '/pm/phase/' + str(P1) + '/start', token=tok)
    expect('PM-003d', '启动阶段1', r)
    s, r, _ = call('POST', '/pm/phase/' + str(P1) + '/complete', token=tok)
    expect_err('PM-013a', '未评审时完成阶段被拒绝', r, '评审')
    s, r, _ = call('POST', '/pm/gate', {'projectId': PID, 'phaseId': P1, 'reviewType': 'EXIT',
                                          'reviewResult': 'FAIL', 'reviewSummary': '验收失败评审'}, token=tok)
    expect('PM-013b', '提交 FAIL 评审', r)
    s, r, _ = call('POST', '/pm/phase/' + str(P1) + '/complete', token=tok)
    expect_err('PM-013c', '评审 FAIL 时完成阶段被拒绝', r, '评审')
    s, r, _ = call('POST', '/pm/gate', {'projectId': PID, 'phaseId': P1, 'reviewType': 'EXIT',
                                          'reviewResult': 'PASS', 'reviewSummary': '验收通过评审'}, token=tok)
    expect('PM-013d', '提交 PASS 评审', r)
    s, r, _ = call('POST', '/pm/phase/' + str(P1) + '/complete', token=tok)
    expect('PM-013e', '评审 PASS 后完成阶段', r)
    s, ph1, _ = call('GET', '/pm/phase/' + str(P1), token=tok)
    ph1d = data_of(ph1) or {}
    check('PM-013f', '阶段评审结果与放行标记回写正确',
          ph1d.get('status') == 'COMPLETED' and ph1d.get('gateResult') == 'PASS' and ph1d.get('allowNextPhase') == 1,
          'status=%s gate=%s allow=%s' % (ph1d.get('status'), ph1d.get('gateResult'), ph1d.get('allowNextPhase')))

    # ============ PM-004/005 任务与多共同负责人 ============
    task_body = {
        'projectId': PID, 'phaseId': P1, 'taskName': '结构设计任务', 'taskType': 'NORMAL', 'ownerUserId': ADMIN,
        'plannedStartAt': '2026-12-09 09:00:00', 'plannedEndAt': '2026-12-15 18:00:00', 'estimatedHours': 16,
        'members': [
            {'userId': ADMIN, 'roleCode': 'RESPONSIBLE', 'isPrimary': 1},
            {'userId': COUSER, 'roleCode': 'RESPONSIBLE', 'isPrimary': 0}
        ]
    }
    s, r, _ = call('POST', '/pm/task', task_body, token=tok)
    T1 = data_of(r)
    expect('PM-004a', '创建任务（多共同负责人）', r)
    s, r, _ = call('POST', '/pm/task', {
        'projectId': PID, 'phaseId': P1, 'taskName': '样件试制任务', 'taskType': 'NORMAL', 'ownerUserId': ADMIN,
        'plannedStartAt': '2026-12-16 09:00:00', 'plannedEndAt': '2026-12-25 18:00:00', 'estimatedHours': 8,
        'members': [{'userId': ADMIN, 'roleCode': 'RESPONSIBLE', 'isPrimary': 1}]
    }, token=tok)
    T2 = data_of(r)
    expect('PM-004b', '创建任务2（保留未完成用于结项校验）', r)
    s, td, _ = call('GET', '/pm/task/' + str(T1), token=tok)
    t1d = data_of(td) or {}
    ms = t1d.get('members') or []
    check('PM-005a', '一个任务多名共同负责人均能正确保存',
          len(ms) == 2 and len({m.get('userId') for m in ms}) == 2 and sum(1 for m in ms if m.get('isPrimary') == 1) == 1,
          'members=%s' % [(m.get('userId'), m.get('isPrimary')) for m in ms])
    tno = ((t1d.get('task') or {}).get('taskNo')) if isinstance(t1d, dict) else None
    check('PM-005b', '任务编号按规则生成 TSK-', bool(tno) and str(tno).startswith('TSK-'), 'taskNo=' + str(tno))

    # E3 时间倒挂
    s, r, _ = call('POST', '/pm/task', {
        'projectId': PID, 'phaseId': P1, 'taskName': '时间倒挂任务', 'taskType': 'NORMAL', 'ownerUserId': ADMIN,
        'plannedStartAt': '2026-12-20 09:00:00', 'plannedEndAt': '2026-12-10 18:00:00'
    }, token=tok)
    expect_err('E3', '任务结束时间早于开始时间被拒绝', r, '早于')

    # E2 任务负责人停用/不存在
    s, r, _ = call('POST', '/pm/task', {
        'projectId': PID, 'phaseId': P1, 'taskName': '停用负责人任务', 'taskType': 'NORMAL', 'ownerUserId': DISABLED,
        'plannedStartAt': '2026-12-09 09:00:00', 'plannedEndAt': '2026-12-10 18:00:00',
        'members': [{'userId': DISABLED, 'roleCode': 'RESPONSIBLE'}]
    }, token=tok)
    check('E2-c', '停用用户不能被指派为任务负责人/成员', code_of(r) != 200,
          'code=%s msg=%s' % (code_of(r), msg_of(r)[:160]))
    s, r, _ = call('POST', '/pm/task', {
        'projectId': PID, 'phaseId': P1, 'taskName': '不存在负责人任务', 'taskType': 'NORMAL', 'ownerUserId': '1',
        'plannedStartAt': '2026-12-09 09:00:00', 'plannedEndAt': '2026-12-10 18:00:00',
        'members': [{'userId': '1', 'roleCode': 'RESPONSIBLE'}]
    }, token=tok)
    check('E2-d', '不存在用户不能被指派为任务负责人/成员', code_of(r) != 200,
          'code=%s msg=%s' % (code_of(r), msg_of(r)[:160]))

    # ============ PM-006 任务依赖 + E4 循环 ============
    s, r, _ = call('POST', '/pm/task/dependency', {'projectId': PID, 'predecessorTaskId': T1,
                                                   'successorTaskId': T2, 'dependencyType': 'FS'}, token=tok)
    expect('PM-006a', '创建任务依赖 T1→T2', r)
    s, r, _ = call('POST', '/pm/task/dependency', {'projectId': PID, 'predecessorTaskId': T2,
                                                   'successorTaskId': T1, 'dependencyType': 'FS'}, token=tok)
    expect_err('E4-a', '循环依赖被拒绝', r, '环路')
    s, r, _ = call('POST', '/pm/task/dependency', {'projectId': PID, 'predecessorTaskId': T1,
                                                   'successorTaskId': T1}, token=tok)
    expect_err('E4-b', '任务依赖自身被拒绝', r, '自身')
    s, r, _ = call('POST', '/pm/task/dependency', {'projectId': PID, 'predecessorTaskId': T1,
                                                   'successorTaskId': T2}, token=tok)
    expect_err('E4-c', '重复依赖被拒绝', r, '已存在')

    # ============ 跨项目隔离（修改/依赖） ============
    s, r, _ = call('POST', '/pm/project', {
        'projectName': PNAME + '-B', 'customerId': CUST, 'projectSource': 'INTERNAL', 'priority': 'NORMAL',
        'ownerUserId': ADMIN, 'planStartDate': '2026-12-09', 'planEndDate': '2027-01-31', 'baseCurrency': 'CNY'
    }, token=tok)
    PIDB = data_of(r)
    check('INT-1a', '第二个项目创建（用于跨项目测试）', code_of(r) == 200 and PIDB, 'id=' + str(PIDB))
    s, r, _ = call('POST', '/pm/task', {
        'projectId': PIDB, 'taskName': 'B项目任务', 'taskType': 'NORMAL', 'ownerUserId': ADMIN,
        'plannedStartAt': '2026-12-09 09:00:00', 'plannedEndAt': '2026-12-10 18:00:00',
        'members': [{'userId': ADMIN, 'roleCode': 'RESPONSIBLE', 'isPrimary': 1}]
    }, token=tok)
    TB = data_of(r)
    check('INT-1b', 'B项目任务创建', code_of(r) == 200 and TB, 'id=' + str(TB))
    s, r, _ = call('POST', '/pm/task/dependency', {'projectId': PID, 'predecessorTaskId': T1,
                                                   'successorTaskId': TB, 'dependencyType': 'FS'}, token=tok)
    expect_err('INT-1c', '跨项目依赖被拒绝', r, '同一项目')
    t1ver = t1d.get('version')
    s, r, _ = call('PUT', '/pm/task', {'id': T1, 'projectId': PIDB, 'taskName': '越权改名', 'version': t1ver}, token=tok)
    check('INT-1d', '按 ID 修改任务时跨项目移动被拒绝', code_of(r) != 200,
          'code=%s msg=%s' % (code_of(r), msg_of(r)[:160]))

    # ============ PM-007 工时 ============
    s, r, _ = call('POST', '/pm/worklog', {'projectId': PID, 'taskId': T1, 'userId': ADMIN,
                                            'workDate': '2026-12-09', 'workHours': 2,
                                            'workContent': '验收工时', 'workType': 'NORMAL'}, token=tok)
    WID = data_of(r)
    expect('PM-007a', '登记工时', r)
    s, r, _ = call('POST', '/pm/worklog/' + str(WID) + '/confirm', token=tok)
    expect('PM-007b', '确认工时', r)
    s, wl, _ = call('GET', '/pm/worklog/list?projectId=' + PID + '&pageNum=1&pageSize=10', token=tok)
    rows = wl.get('rows') if isinstance(wl, dict) else None
    wok = bool(rows) and str(rows[0].get('taskId')) == str(T1) and str(rows[0].get('userId')) == str(ADMIN)
    check('PM-007c', '工时正确归属任务与人员', wok, 'rows=%s' % str(rows[:1])[:200])
    s, r, _ = call('POST', '/pm/worklog', {'taskId': T1, 'workDate': '2026-12-09', 'workHours': 0.5,
                                            'workContent': '工时项目归属校验', 'workType': 'NORMAL'}, token=tok)
    check('PM-007d', '工时项目ID缺省时由任务回填', code_of(r) == 200, 'code=%s msg=%s' % (code_of(r), msg_of(r)[:120]))

    # ============ 任务执行（T1 完成，T2 保持未完成） ============
    s, r, _ = call('POST', '/pm/task/' + str(T1) + '/action', {'action': 'START'}, token=tok)
    expect('TASK-1', '任务1开始', r)
    s, r, _ = call('POST', '/pm/task/' + str(T1) + '/action', {'action': 'PROGRESS', 'progressPercent': 50}, token=tok)
    expect('TASK-2', '任务1进度 50%', r)
    s, td, _ = call('GET', '/pm/task/' + str(T1), token=tok)
    ms = (data_of(td) or {}).get('members') or []
    for m in ms:
        if m.get('roleCode') == 'RESPONSIBLE':
            s, r, _ = call('PUT', '/pm/task/' + str(T1) + '/member/' + str(m.get('id')) +
                           '/status?memberStatus=COMPLETED&remark=accept', None, token=tok)
            check('TASK-3-' + str(m.get('id'))[-4:], '共同责任人个人责任完成', code_of(r) == 200,
                  'code=%s msg=%s' % (code_of(r), msg_of(r)[:100]))
    s, r, _ = call('POST', '/pm/task/' + str(T1) + '/action', {'action': 'COMPLETE', 'completedRemark': '验收完成'}, token=tok)
    expect('TASK-4', '全部共同责任人完成后任务可完成', r)
    s, r, _ = call('POST', '/pm/task/' + str(T2) + '/action', {'action': 'START'}, token=tok)
    expect('TASK-5', '任务2开始（结项前故意保持未完成）', r)
    s, r, _ = call('POST', '/pm/task/' + str(T2) + '/action', {'action': 'PROGRESS', 'progressPercent': 50}, token=tok)
    expect('TASK-6', '任务2进度 50%', r)

    # ============ PM-008/009 预算 ============
    s, r, _ = call('POST', '/pm/budget', {'projectId': PID, 'currency': 'CNY', 'items': [{
        'costCategory': 'MATERIAL', 'itemName': '材料费', 'periodStart': '2026-12-01', 'periodEnd': '2027-03-31',
        'budgetQty': 10, 'unitPrice': 1000, 'budgetAmount': 10000, 'allocationRequired': 1}]}, token=tok)
    BID = data_of(r)
    expect('PM-008a', '创建预算', r)
    s, bd, _ = call('GET', '/pm/budget/' + str(BID), token=tok)
    bvo = data_of(bd) or {}
    bud = bvo.get('budget') or {}
    items = bvo.get('items') or []
    tv = bud.get('totalBudgetAmount')
    try:
        tvok = abs(float(tv) - 10000.0) < 0.001
    except (TypeError, ValueError):
        tvok = False
    check('PM-008b', '预算总额=明细合计 10000', tvok and len(items) == 1,
          'total=%s items=%s' % (tv, len(items)))
    s, r, _ = call('POST', '/pm/budget/' + str(BID) + '/activate', token=tok)
    expect('PM-008c', '预算生效', r)
    s, bd, _ = call('GET', '/pm/budget/' + str(BID), token=tok)
    bvo = data_of(bd) or {}
    bud = bvo.get('budget') or {}
    check('PM-008d', '预算状态 ACTIVE 且版本=1', bud.get('status') == 'ACTIVE' and str(bud.get('budgetVersion')) == '1',
          'status=%s ver=%s' % (bud.get('status'), bud.get('budgetVersion')))
    curver = bud.get('version')
    s, r, _ = call('POST', '/pm/budget/' + str(BID) + '/change', {'version': curver, 'changeReason': '验收调整', 'items': [{
        'costCategory': 'MATERIAL', 'itemName': '材料费', 'periodStart': '2026-12-01', 'periodEnd': '2027-03-31',
        'budgetQty': 12, 'unitPrice': 1000, 'budgetAmount': 12000, 'allocationRequired': 1}]}, token=tok)
    expect('PM-008e', '预算变更到 12000', r)
    s, ch, _ = call('GET', '/pm/budget/changes?projectId=' + PID + '&pageNum=1&pageSize=10', token=tok)
    chs = ch.get('rows') if isinstance(ch, dict) else []
    ch0 = chs[0] if chs else {}
    def numeq(v, target):
        try: return abs(float(v) - target) < 0.001
        except (TypeError, ValueError): return False
    check('PM-008f', '预算变更记录 from/to 版本与金额',
          str(ch0.get('fromVersion')) == '1' and str(ch0.get('toVersion')) == '2'
          and numeq(ch0.get('beforeAmount'), 10000) and numeq(ch0.get('afterAmount'), 12000),
          'change=%s' % str(ch0)[:240])
    s, bd, _ = call('GET', '/pm/budget/' + str(BID), token=tok)
    bvo = data_of(bd) or {}
    item_id = (bvo.get('items') or [{}])[0].get('id')
    s, r, _ = call('PUT', '/pm/budget/' + str(BID) + '/allocation', {'budgetId': BID, 'budgetItemId': item_id,
        'lines': [{'phaseId': P1, 'allocationAmount': 6000, 'allocationNote': '阶段分配'}]}, token=tok)
    expect('PM-009a', '阶段预算分配 6000', r)
    s, bd, _ = call('GET', '/pm/budget/' + str(BID), token=tok)
    allocs = (data_of(bd) or {}).get('allocations') or []
    try:
        amtok = abs(float(allocs[0].get('allocationAmount')) - 6000.0) < 0.001 if allocs else False
    except (TypeError, ValueError):
        amtok = False
    check('PM-009b', '阶段预算归属正确', len(allocs) == 1 and str(allocs[0].get('phaseId')) == str(P1) and amtok,
          'allocs=%s' % str(allocs[:1])[:220])
    s, r, _ = call('PUT', '/pm/budget/' + str(BID) + '/allocation', {'budgetId': BID, 'budgetItemId': item_id,
        'lines': [{'phaseId': P1, 'allocationAmount': 999999}]}, token=tok)
    check('PM-009c', '阶段分配超过预算明细金额被拒绝', code_of(r) != 200,
          'code=%s msg=%s' % (code_of(r), msg_of(r)[:160]))

    # E9 预算并发（同版本）+ 缺版本绕过
    s, bd, _ = call('GET', '/pm/budget/' + str(BID), token=tok)
    vnow = ((data_of(bd) or {}).get('budget') or {}).get('version')
    def mk_change(amount):
        return {'version': vnow, 'changeReason': '并发验收', 'items': [{
            'costCategory': 'MATERIAL', 'itemName': '材料费', 'periodStart': '2026-12-01', 'periodEnd': '2027-03-31',
            'budgetQty': 13, 'unitPrice': 1000, 'budgetAmount': amount, 'allocationRequired': 1}]}
    with ThreadPoolExecutor(max_workers=2) as ex:
        f1 = ex.submit(call, 'POST', '/pm/budget/' + str(BID) + '/change', mk_change(13000), tok)
        f2 = ex.submit(call, 'POST', '/pm/budget/' + str(BID) + '/change', mk_change(14000), tok)
        r1 = f1.result()[1]; r2 = f2.result()[1]
    codes = sorted([str(code_of(r1)), str(code_of(r2))])
    check('E9-a', '并发修改同一预算不会双覆盖（一成一败）', codes in (['200', '409'], ['409', '200'], ['200', '500'], ['500', '200']),
          'codes=' + str(codes) + ' msgs=' + str([msg_of(r1)[:60], msg_of(r2)[:60]]))
    s, r, _ = call('POST', '/pm/budget/' + str(BID) + '/change', {'changeReason': '缺版本号修改', 'items': [{
        'costCategory': 'MATERIAL', 'itemName': '材料费', 'periodStart': '2026-12-01', 'periodEnd': '2027-03-31',
        'budgetQty': 15, 'unitPrice': 1000, 'budgetAmount': 15000, 'allocationRequired': 1}]}, token=tok)
    check('E9-b', '预算变更缺少版本号时仍被乐观锁保护', code_of(r) != 200,
          'code=%s msg=%s' % (code_of(r), msg_of(r)[:160]))
    # 收口回 12000，保证结项预算平衡
    s, bd, _ = call('GET', '/pm/budget/' + str(BID), token=tok)
    bv = data_of(bd) or {}
    curver = (bv.get('budget') or {}).get('version')
    call('POST', '/pm/budget/' + str(BID) + '/change', {'version': curver, 'changeReason': '验收收口', 'items': [{
        'costCategory': 'MATERIAL', 'itemName': '材料费', 'periodStart': '2026-12-01', 'periodEnd': '2027-03-31',
        'budgetQty': 12, 'unitPrice': 1000, 'budgetAmount': 12000, 'allocationRequired': 1}]}, token=tok)

    # ============ PM-010 成本 + E5 超预算 ============
    s, r, _ = call('POST', '/pm/cost', {'projectId': PID, 'costCategory': 'MATERIAL', 'costSourceType': 'MANUAL',
                                         'description': '验收材料成本', 'amount': 500, 'currency': 'CNY',
                                         'costDate': '2026-12-09'}, token=tok)
    CID = data_of(r)
    expect('PM-010a', '登记成本', r)
    s, r, _ = call('POST', '/pm/cost/' + str(CID) + '/confirm', token=tok)
    expect('PM-010b', '确认成本', r)
    s, cl, _ = call('GET', '/pm/cost/list?projectId=' + PID + '&pageNum=1&pageSize=10', token=tok)
    crows = cl.get('rows') if isinstance(cl, dict) else []
    check('PM-010c', '成本列表返回确认状态', bool(crows) and str(crows[0].get('approvalStatus')) == 'CONFIRMED',
          'row=%s' % str(crows[:1])[:200])
    s, r, _ = call('POST', '/pm/cost', {'projectId': PID, 'costCategory': 'MATERIAL', 'costSourceType': 'MANUAL',
                                         'description': '超预算成本', 'amount': 20000, 'currency': 'CNY',
                                         'costDate': '2026-12-09'}, token=tok)
    CID2 = data_of(r)
    over_blocked = code_of(r) != 200
    if not over_blocked and CID2:
        call('POST', '/pm/cost/' + str(CID2) + '/confirm', token=tok)
    check('E5', '成本超过项目控制额度时按预算控制规则处理（应阻止或有明确提示）', over_blocked,
          'code=%s msg=%s' % (code_of(r), msg_of(r)[:200]))

    # ============ PM-012 问题流转 ============
    s, r, _ = call('POST', '/pm/issue', {'projectId': PID, 'phaseId': P1, 'issueType': 'TECHNICAL',
                                          'severity': 'HIGH', 'title': '验收问题已闭环',
                                          'description': '用于状态流转验证', 'ownerUserId': ADMIN}, token=tok)
    IID = data_of(r)
    expect('PM-012a', '登记问题', r)
    for st in ('IN_PROGRESS', 'RESOLVED', 'CLOSED'):
        s, r, _ = call('POST', '/pm/issue/' + str(IID) + '/status', {'status': st}, token=tok)
        expect('PM-012-' + st, '问题流转到 ' + st, r)
    s, r, _ = call('POST', '/pm/issue', {'projectId': PID, 'phaseId': P1, 'issueType': 'TECHNICAL',
                                          'severity': 'HIGH', 'title': '验收阻断问题',
                                          'description': '结项前保持打开，验证门禁', 'ownerUserId': ADMIN}, token=tok)
    IOPEN = data_of(r)
    check('PM-012b', '创建未关闭严重问题（用于结项门禁）', code_of(r) == 200, 'id=' + str(IOPEN))

    # ============ 需求/研发档案（支撑） ============
    s, r, _ = call('POST', '/pm/requirement', {'projectId': PID, 'requirementType': 'FUNCTIONAL',
                                                'requirementName': '验收需求', 'requirementDesc': '验收需求内容',
                                                'acceptanceCriteria': '通过验收', 'priority': 'NORMAL',
                                                'sourceType': 'CUSTOMER'}, token=tok)
    RQID = data_of(r)
    expect('REQ-1', '创建需求', r)
    s, rd, _ = call('GET', '/pm/requirement/' + str(RQID), token=tok)
    rqv = ((data_of(rd) or {}).get('requirement') or {}).get('version', 0)
    s, r, _ = call('POST', '/pm/requirement/' + str(RQID) + '/revise', {'version': rqv, 'changeReason': '验收修订',
                                                                          'requirementName': '验收需求V2',
                                                                          'requirementType': 'FUNCTIONAL',
                                                                          'requirementDesc': 'V2', 'acceptanceCriteria': 'V2通过',
                                                                          'priority': 'HIGH', 'sourceType': 'CUSTOMER'}, token=tok)
    expect('REQ-2', '需求修订生成新版本', r)
    s, rl, _ = call('GET', '/pm/requirement/list?projectId=' + PID + '&pageNum=1&pageSize=10', token=tok)
    rlrows = rl.get('rows') if isinstance(rl, dict) else []
    statuses = [x.get('status') for x in rlrows]
    check('REQ-3', '旧版本关闭（CLOSED）且保留新版本', 'CLOSED' in statuses and len(rlrows) >= 2, 'statuses=' + str(statuses))

    s, r, _ = call('POST', '/pm/rd', {'projectId': PID, 'customerProductModel': 'ACC-1', 'targetSampleQty': 3,
                                       'targetSampleDate': '2027-01-10', 'rdLeaderUserId': ADMIN}, token=tok)
    expect('RD-1', '创建研发档案', r)

    # ============ PM-011 文件 ============
    fcontent = ('PM ACCEPT FILE ' + STAMP).encode() * 2
    s, r, _ = upload('/pm/file/upload', {'projectId': PID, 'remark': '验收文件'}, 'accept.txt', fcontent, tok)
    fd = data_of(r) or {}
    FID = fd.get('id') if isinstance(fd, dict) else None
    expect('PM-011a', '上传项目文件', r)
    check('PM-011b', '上传后扫描状态 PENDING', fd.get('scanStatus') == 'PENDING', 'scan=' + str(fd.get('scanStatus')))
    s, dl, _ = call('GET', '/pm/file/' + str(FID) + '/download', token=tok)
    denied = (not is_bytes(dl)) and isinstance(dl, dict) and '扫描' in msg_of(dl)
    check('PM-011c', '未扫描通过禁止下载（结构化拒绝）', denied, 'resp=%s' % (str(dl)[:160] if not is_bytes(dl) else 'bytes'))
    s, r, _ = call('POST', '/pm/file/' + str(FID) + '/scan-result', {'scanStatus': 'CLEAN', 'remark': '验收扫描'}, token=tok)
    expect('PM-011d', '回写扫描结果 CLEAN', r)
    s, dl, _ = call('GET', '/pm/file/' + str(FID) + '/download', token=tok)
    check('PM-011e', '扫描通过后可下载且内容长度一致', is_bytes(dl) and len(dl) == len(fcontent),
          'bytes=%s' % (len(dl) if is_bytes(dl) else str(dl)[:120]))
    s, r, _ = call('POST', '/pm/file/permission', {'projectId': PID, 'targetType': 'USER', 'targetId': COUSER,
                                                    'resourceType': 'FILE', 'resourceId': FID,
                                                    'permissionCode': 'DOWNLOAD'}, token=tok)
    expect('PM-011f', '授权文件下载权限', r)
    s, r, _ = call('POST', '/pm/file/permission', {'projectId': PID, 'targetType': 'USER', 'targetId': COUSER,
                                                    'resourceType': 'FILE', 'resourceId': FID,
                                                    'permissionCode': 'DOWNLOAD'}, token=tok)
    expect_err('PM-011g', '重复授权被拒绝', r, '已存在')
    s, pl, _ = call('GET', '/pm/file/permission/list?projectId=' + PID, token=tok)
    check('PM-011h', '授权列表返回 grante 记录', len(data_of(pl) or []) >= 1, 'count=' + str(len(data_of(pl) or [])))
    s, r, _ = upload('/pm/file/' + str(FID) + '/version', {'remark': '验收版本2'}, 'accept_v2.txt', fcontent + b'v2', tok)
    expect('PM-011i', '上传新版本', r)
    s, meta, _ = call('GET', '/pm/file/' + str(FID) + '/meta', token=tok)
    mvo = data_of(meta) or {}
    vers = mvo.get('versions') or []
    fobj = mvo.get('file') or {}
    check('PM-011j', '新版本上传后回到 PENDING 且版本号递增',
          fobj.get('scanStatus') == 'PENDING' and len(vers) == 2 and sorted([v.get('versionNo') for v in vers]) == [1, 2],
          'scan=%s versions=%s' % (fobj.get('scanStatus'), [v.get('versionNo') for v in vers]))
    call('POST', '/pm/file/' + str(FID) + '/scan-result', {'scanStatus': 'CLEAN', 'remark': 'v2 扫描'}, token=tok)
    s, al, _ = call('GET', '/pm/file/access-log/list?projectId=' + PID + '&pageNum=1&pageSize=20', token=tok)
    arows = al.get('rows') if isinstance(al, dict) else []
    resultset = {(a.get('actionCode'), a.get('resultCode')) for a in arows}
    check('PM-011k', '访问审计记录包含成功与拒绝', ('DOWNLOAD', 'SUCCESS') in resultset and ('DOWNLOAD', 'DENIED') in resultset,
          'log=%s' % str(sorted(resultset)))

    # ============ 结项门禁（多条件） ============
    # 交付物：先只创建不交付
    s, r, _ = call('POST', '/pm/deliverable', {'projectId': PID, 'phaseId': P1, 'deliverableName': '验收交付物',
                                                'deliverableType': 'DOCUMENT', 'ownerUserId': ADMIN}, token=tok)
    DID = data_of(r)
    expect('DLV-1', '创建交付物', r)
    # BOM 关联
    s, r, _ = call('POST', '/pm/rd/bom/link', {'projectId': PID, 'bomId': 2126903542865620992,
                                                'bomVersionId': 2126903542865620992}, token=tok)
    expect('INT-2a', '关联唯一 BOM', r)
    s, r, _ = call('POST', '/pm/rd/bom/link', {'projectId': PID, 'bomId': 2126903542865620992,
                                                'bomVersionId': 2126903542865620992}, token=tok)
    expect_err('INT-2b', '重复关联同一 BOM 版本被拒绝', r, '无需重复')
    s, r, _ = call('POST', '/pm/rd/bom/link', {'projectId': PIDB, 'bomId': 2126903542865620992,
                                                'bomVersionId': 999999999999}, token=tok)
    check('INT-2c', '关联不存在的 BOM 版本被拒绝（版本有效性校验）', code_of(r) != 200,
          'code=%s msg=%s' % (code_of(r), msg_of(r)[:160]))

    s, ck, _ = call('GET', '/pm/closure/check/' + PID, token=tok)
    ckd = data_of(ck) or {}
    failed_codes = [i.get('code') for i in (ckd.get('items') or []) if i.get('result') != 'PASS']
    check('PM-014a', '存在未交付交付物/未关闭问题时结项检查不通过',
          ckd.get('passed') is False and 'DELIVERABLE_COMPLETE' in failed_codes and 'NO_OPEN_SEVERE_ISSUE' in failed_codes,
          'passed=%s failed=%s' % (ckd.get('passed'), failed_codes))
    s, r, _ = call('POST', '/pm/closure/close/' + PID, {'summary': '验收结项申请'}, token=tok)
    expect_err('PM-014b', '检查不通过时结项被拒绝', r, '结项检查未通过')
    s, det, _ = call('GET', '/pm/project/' + PID, token=tok)
    check('PM-014c', '拒绝后项目仍为 ACTIVE', (det.get('data') or {}).get('status') == 'ACTIVE',
          'status=' + str((det.get('data') or {}).get('status')))
    rej = sql("SELECT COUNT(*) FROM aerps.pm_project_closure WHERE project_id=%s AND closure_status='REJECTED' AND is_deleted=0" % PID)
    check('PM-014d', '拒绝记录以 REJECTED 持久化（审计）', rej and rej[0][0] != '0', 'rejected=' + str(rej))

    # 关闭问题、交付交付物（任务 T2 仍未完成）
    for st in ('IN_PROGRESS', 'RESOLVED', 'CLOSED'):
        s, r, _ = call('POST', '/pm/issue/' + str(IOPEN) + '/status', {'status': st}, token=tok)
        expect('PM-014e-' + st, '关闭阻断问题-' + st, r)
    s, dd, _ = call('GET', '/pm/deliverable/' + str(DID), token=tok)
    dver = (data_of(dd) or {}).get('version')
    s, r, _ = call('POST', '/pm/deliverable/' + str(DID) + '/review',
                   {'reviewStatus': 'APPROVED', 'remark': '验收审核', 'version': dver}, token=tok)
    expect('PM-014f', '交付物审核通过', r)
    s, dd, _ = call('GET', '/pm/deliverable/' + str(DID), token=tok)
    dver = (data_of(dd) or {}).get('version')
    s, r, _ = call('POST', '/pm/deliverable/' + str(DID) + '/deliver', {'remark': '验收交付', 'version': dver}, token=tok)
    expect('PM-014g', '交付物交付', r)

    s, ck, _ = call('GET', '/pm/closure/check/' + PID, token=tok)
    ckd = data_of(ck) or {}
    passed = ckd.get('passed')
    s, t2d, _ = call('GET', '/pm/task/' + str(T2), token=tok)
    t2status = (((data_of(t2d) or {}).get('task')) or {}).get('status')
    check('E7', '仍有未完成任务时结项检查应阻止', passed is False,
          'passed=%s task2=%s items=%s' % (passed, t2status,
          [(i.get('code'), i.get('result')) for i in (ckd.get('items') or [])]))
    check('PM-014h', '其余结项条件（预算/成本/问题/交付物/BOM）全部通过',
          all(i.get('result') == 'PASS' for i in (ckd.get('items') or [])) if ckd.get('items') else False,
          'items=%s' % [(i.get('code'), i.get('result')) for i in (ckd.get('items') or [])])

    # E10 并发结项 + PM-014 正式结项
    def do_close():
        return call('POST', '/pm/closure/close/' + PID, {'summary': '并发结项验收入口'}, tok)
    with ThreadPoolExecutor(max_workers=2) as ex:
        f1 = ex.submit(do_close); f2 = ex.submit(do_close)
        c1 = f1.result()[1]; c2 = f2.result()[1]
    c_codes = sorted([str(code_of(c1)), str(code_of(c2))])
    closed_rows = sql("SELECT COUNT(*) FROM aerps.pm_project_closure WHERE project_id=%s AND closure_status='CLOSED' AND is_deleted=0" % PID)
    n_closed = int(closed_rows[0][0]) if closed_rows else -1
    check('E10-a', '并发重复结项不重复生成结项记录（幂等）', n_closed <= 1,
          'codes=%s closed_records=%s' % (str(c_codes), n_closed))
    s, det, _ = call('GET', '/pm/project/' + PID, token=tok)
    st = (det.get('data') or {}).get('status')
    check('PM-014i', '结项成功后项目状态 CLOSED', st == 'CLOSED', 'status=' + str(st) +
          ' closecodes=' + str(c_codes))
    s, r, _ = call('POST', '/pm/closure/close/' + PID, {'summary': '重复提交'}, token=tok)
    expect_err('E10-b', '已结项后重复提交结项被拒绝', r, '仅进行中')
    s, sl, _ = call('GET', '/pm/project/' + PID + '/status-log', token=tok)
    slacts = [x.get('actionCode') for x in (data_of(sl) or [])]
    check('PM-014j', '状态日志记录结项 CLOSE', 'CLOSE' in slacts, 'actions=' + str(slacts))

    # ============ PM-015 结项后只读 ============
    checks = []
    s, r, _ = call('POST', '/pm/task', {'projectId': PID, 'taskName': '结项后任务', 'taskType': 'NORMAL',
                                         'ownerUserId': ADMIN, 'plannedStartAt': '2026-12-09 09:00:00',
                                         'plannedEndAt': '2026-12-10 18:00:00'}, token=tok)
    checks.append(('任务', r))
    s, bd, _ = call('GET', '/pm/budget/' + str(BID), token=tok)
    curver = ((data_of(bd) or {}).get('budget') or {}).get('version')
    s, r, _ = call('POST', '/pm/budget/' + str(BID) + '/change', {'version': curver, 'changeReason': '结项后修改', 'items': [{
        'costCategory': 'MATERIAL', 'itemName': '材料费', 'periodStart': '2026-12-01', 'periodEnd': '2027-03-31',
        'budgetQty': 9, 'unitPrice': 1000, 'budgetAmount': 9000}]}, token=tok)
    checks.append(('预算', r))
    s, r, _ = upload('/pm/file/upload', {'projectId': PID, 'remark': '结项后上传'}, 'after.txt', b'x', tok)
    checks.append(('文件', r))
    s, r, _ = call('POST', '/pm/member', {'projectId': PID, 'userId': COUSER, 'roleCode': 'PM'}, token=tok)
    checks.append(('成员', r))
    s, r, _ = call('POST', '/pm/issue', {'projectId': PID, 'issueType': 'TECHNICAL', 'severity': 'LOW',
                                          'title': '结项后问题', 'description': '结项后修改验证', 'ownerUserId': ADMIN}, token=tok)
    checks.append(('问题', r))
    s, r, _ = call('POST', '/pm/phase', {'projectId': PID, 'phaseName': '结项后阶段'}, token=tok)
    checks.append(('阶段', r))
    allblocked = all(code_of(x) != 200 for _, x in checks)
    detail = ';'.join('%s:code=%s msg=%s' % (n, code_of(x), msg_of(x)[:40]) for n, x in checks)
    check('PM-015', '结项后任务/预算/文件/成员/问题/阶段的修改全部被拒绝', allblocked, detail)

    # 重开
    s, r, _ = call('POST', '/pm/closure/reopen/' + PID, {'reason': '验收回退验证'}, token=tok)
    expect('PM-014k', '结项后可按流程重开', r)
    s, det, _ = call('GET', '/pm/project/' + PID, token=tok)
    check('PM-014l', '重开后项目回到 ACTIVE', (det.get('data') or {}).get('status') == 'ACTIVE',
          'status=' + str((det.get('data') or {}).get('status')))

    # ============ E8 非项目成员访问受控文件 ============
    menu_ids = sql("SELECT GROUP_CONCAT(menu_id) FROM aerps.sys_menu WHERE perms IN ('pm:file:list','pm:file:query','pm:file:download')")
    mids = menu_ids[0][0] if menu_ids and menu_ids[0] else ''
    have = sql("SELECT GROUP_CONCAT(menu_id) FROM aerps.sys_role_menu WHERE role_id=2")
    have_set = set((have[0][0] or '').split(',')) if have and have[0] else set()
    add_ids = [m for m in mids.split(',') if m and m not in have_set]
    sql("INSERT INTO aerps.sys_user (user_id, dept_id, user_name, cn_name, user_type, password, status, del_flag, create_by, create_time) "
        "SELECT %s, dept_id, '%s', '验收审计用户', '00', password, '0', '0', 'admin', NOW() FROM aerps.sys_user WHERE user_id=%s" %
        (AUDIT_UID, AUDIT_LOGIN, ADMIN))
    sql("INSERT INTO aerps.sys_user_role (user_id, role_id) VALUES (%s, 2)" % AUDIT_UID)
    for m in add_ids:
        sql("INSERT IGNORE INTO aerps.sys_role_menu (role_id, menu_id) VALUES (2, %s)" % m)
    atok = login(AUDIT_LOGIN, 'admin123')
    check('E8-a', '验收用非管理员账号可登录', bool(atok), 'token_len=' + str(len(atok)))
    if atok:
        s, fl, _ = call('GET', '/pm/file/list?projectId=' + PID + '&pageNum=1&pageSize=10', token=atok)
        arows = fl.get('rows') if isinstance(fl, dict) else []
        check('E8-b', '非项目成员列他人项目文件被项目级隔离拦截', code_of(fl) == 403,
              'code=%s msg=%s' % (code_of(fl), msg_of(fl)[:120]))
        s, dl, _ = call('GET', '/pm/file/' + str(FID) + '/download', token=atok)
        allowed = is_bytes(dl)
        check('E8-c', '非项目成员且无文件授权时下载应被拒绝', not allowed,
              'result=' + ('DOWNLOADED_BYTES=' + str(len(dl)) if allowed else 'blocked:' + msg_of(dl)[:120]))
        s, pr, _ = call('GET', '/pm/project/' + PID, token=atok)
        check('E8-d', '无 pm:project:query 权限时项目详情被 RBAC 拦截', code_of(pr) != 200,
              'code=%s msg=%s' % (code_of(pr), msg_of(pr)[:120]))
        # 正向对照：显式授权后非成员应可读/可下载（证明授权表不是只拦不放）
        s, g, _ = call('POST', '/pm/file/permission', {'projectId': PID, 'targetType': 'USER', 'targetId': AUDIT_UID,
                                                       'resourceType': 'FILE', 'resourceId': FID,
                                                       'permissionCode': 'DOWNLOAD'}, token=tok)
        check('E8-e', '管理员为项目外用户显式授予文件下载权限', code_of(g) == 200,
              'code=%s msg=%s' % (code_of(g), msg_of(g)[:120]))
        s, fl2, _ = call('GET', '/pm/file/list?projectId=' + PID + '&pageNum=1&pageSize=10', token=atok)
        arows2 = fl2.get('rows') if isinstance(fl2, dict) else []
        check('E8-f', '获授权后非成员列表仅返回被授权文件', code_of(fl2) == 200 and len(arows2) == 1
              and str(arows2[0].get('id')) == str(FID),
              'code=%s rows=%s ids=%s' % (code_of(fl2), len(arows2 or []),
                                          [x.get('id') for x in (arows2 or [])]))
        s, dl2, _ = call('GET', '/pm/file/' + str(FID) + '/download', token=atok)
        check('E8-g', '获授权后非成员可下载文件内容', is_bytes(dl2) and code_of(dl2) is None and len(dl2) > 0,
              'result=' + ('DOWNLOADED_BYTES=' + str(len(dl2)) if is_bytes(dl2) else 'blocked:' + msg_of(dl2)[:120]))
    # 清理审计账号与临时授权
    for m in add_ids:
        sql("DELETE FROM aerps.sys_role_menu WHERE role_id=2 AND menu_id=%s" % m)
    sql("DELETE FROM aerps.sys_user_role WHERE user_id=%s" % AUDIT_UID)
    sql("DELETE FROM aerps.sys_user WHERE user_id=%s" % AUDIT_UID)

    # ============ 性能 ============
    perf = []
    for label, path in [
        ('project_list', '/pm/project/list?pageNum=1&pageSize=10'),
        ('task_list', '/pm/task/list?pageNum=1&pageSize=10'),
        ('workbench_stats', '/pm/workbench/stats'),
        ('budget_detail', '/pm/budget/' + str(BID)),
        ('file_list', '/pm/file/list?projectId=' + PID + '&pageNum=1&pageSize=10'),
        ('closure_check', '/pm/closure/check/' + PID),
    ]:
        s, r, dt = call('GET', path, token=tok)
        perf.append((label, round(dt, 1), code_of(r)))
    worst = max(perf, key=lambda x: x[1]) if perf else ('-', 0, 0)
    check('PERF-1', '关键接口响应时间（记录）', True, 'perf_ms=%s worst=%s' % (perf, worst))

    # ============ 清理验收数据 ============
    proj_ids = [str(PID), str(PIDB)]
    tables = sql("SELECT table_name FROM information_schema.columns WHERE table_schema='aerps' AND table_name LIKE 'pm\\_%%' AND column_name='project_id'")
    total_deleted = 0
    try:
        sql("DELETE FROM aerps.pm_file_version WHERE file_id IN (SELECT id FROM aerps.pm_file_object WHERE project_id IN (%s))" % ','.join(proj_ids))
        for t in [x[0] for x in tables]:
            r = sql("DELETE FROM aerps.%s WHERE project_id IN (%s)" % (t, ','.join(proj_ids)))
        sql("DELETE FROM aerps.pm_project WHERE id IN (%s)" % ','.join(proj_ids))
        for pid in proj_ids:
            shutil.rmtree('/users/bennie.zou/tempFile/aerps/uploadPath/pm-file/' + pid, ignore_errors=True)
        residual = sql("SELECT (SELECT COUNT(*) FROM aerps.pm_project WHERE id IN (%s)) + (SELECT COUNT(*) FROM aerps.pm_project_task WHERE project_id IN (%s))" % (','.join(proj_ids), ','.join(proj_ids)))
        gz = sql("SELECT GROUP_CONCAT(table_name) FROM information_schema.tables WHERE table_schema='aerps' AND table_name LIKE 'pm\\_%%' AND (table_name LIKE '%%file%%')")
        check('CLEAN-1', '验收数据清理完成（项目与任务残留为 0）', residual and residual[0][0] == '0',
              'residual=' + str(residual))
    except Exception as e:
        check('CLEAN-1', '验收数据清理完成', False, 'error=' + str(e))

    okn = sum(1 for x in results if x['ok'])
    print('\nSUMMARY|PASS=%d|FAIL=%d|TOTAL=%d|elapsed=%.1fs' % (okn, len(results) - okn, len(results), time.time() - t_start), flush=True)
    with open('/tmp/pm_accept_results.json', 'w', encoding='utf-8') as f:
        json.dump(results, f, ensure_ascii=False, indent=1)
    return 0

if __name__ == '__main__':
    sys.exit(main())
