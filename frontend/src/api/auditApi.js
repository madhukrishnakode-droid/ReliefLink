import axiosInstance from './axiosInstance';

function cleanParams(params = {}) {
  return Object.fromEntries(
    Object.entries(params).filter(([, value]) => value !== '' && value !== null && value !== undefined)
  );
}

function parseFilename(contentDisposition) {
  if (contentDisposition) {
    const match = /filename\*?=(?:UTF-8''|")?([^\";]+)/i.exec(contentDisposition);
    if (match && match[1]) {
      return decodeURIComponent(match[1].replace(/\"/g, '').trim());
    }
  }
  const today = new Date().toISOString().slice(0, 10);
  return `relieflink-audit-history-${today}.csv`;
}

export async function getAuditEvents(params = {}, config = {}) {
  const response = await axiosInstance.get('/api/coordinator/audit', {
    ...config,
    params: cleanParams(params)
  });
  return response.data;
}

export async function getAuditEventById(id) {
  const response = await axiosInstance.get(`/api/coordinator/audit/${id}`);
  return response.data;
}

export async function exportAuditCsv(params = {}) {
  const response = await axiosInstance.get('/api/coordinator/audit/export', {
    params: cleanParams(params),
    responseType: 'blob'
  });

  const filename = parseFilename(response.headers?.['content-disposition']);
  const blobUrl = window.URL.createObjectURL(
    new Blob([response.data], { type: 'text/csv;charset=utf-8;' })
  );
  try {
    const link = document.createElement('a');
    link.href = blobUrl;
    link.setAttribute('download', filename);
    document.body.appendChild(link);
    link.click();
    link.remove();
  } finally {
    window.URL.revokeObjectURL(blobUrl);
  }
  return filename;
}
