import axiosInstance from './axiosInstance';

function cleanParams(params = {}) {
  return Object.fromEntries(
    Object.entries(params).filter(([, value]) => value !== '' && value !== null && value !== undefined)
  );
}

function parseFilename(contentDisposition, fallbackType) {
  if (contentDisposition) {
    const match = /filename\*?=(?:UTF-8''|")?([^\";]+)/i.exec(contentDisposition);
    if (match && match[1]) {
      return decodeURIComponent(match[1].replace(/\"/g, '').trim());
    }
  }
  const today = new Date().toISOString().slice(0, 10);
  return `relieflink-${fallbackType || 'report'}-${today}.csv`;
}

function reportBase(config = {}) {
  return config?.reportScope === 'ADMIN' ? '/api/admin/reports' : '/api/reports';
}

export async function getReportOverview(params = {}, config = {}) {
  const response = await axiosInstance.get(`${reportBase(config)}/overview`, {
    ...config,
    params: cleanParams(params)
  });
  return response.data;
}

export async function getNeedsReport(params = {}, config = {}) {
  const response = await axiosInstance.get(`${reportBase(config)}/needs`, {
    ...config,
    params: cleanParams(params)
  });
  return response.data;
}

export async function getCategoryReport(params = {}, config = {}) {
  const response = await axiosInstance.get(`${reportBase(config)}/categories`, {
    ...config,
    params: cleanParams(params)
  });
  return response.data;
}

export async function getAreaReport(params = {}, config = {}) {
  const response = await axiosInstance.get(`${reportBase(config)}/areas`, {
    ...config,
    params: cleanParams(params)
  });
  return response.data;
}

export async function getResourceUtilizationReport(params = {}, config = {}) {
  const response = await axiosInstance.get(`${reportBase(config)}/resources`, {
    ...config,
    params: cleanParams(params)
  });
  return response.data;
}

export async function getAllocationReport(params = {}, config = {}) {
  const response = await axiosInstance.get(`${reportBase(config)}/allocations`, {
    ...config,
    params: cleanParams(params)
  });
  return response.data;
}

export async function getDeliveryPerformanceReport(params = {}, config = {}) {
  const response = await axiosInstance.get(`${reportBase(config)}/deliveries`, {
    ...config,
    params: cleanParams(params)
  });
  return response.data;
}

export async function getFulfilmentReport(params = {}, config = {}) {
  const response = await axiosInstance.get(`${reportBase(config)}/fulfilment`, {
    ...config,
    params: cleanParams(params)
  });
  return response.data;
}

export async function getPartnerContributionReport(params = {}, config = {}) {
  const response = await axiosInstance.get(`${reportBase(config)}/partners`, {
    ...config,
    params: cleanParams(params)
  });
  return response.data;
}

export async function getVolunteerActivityReport(params = {}, config = {}) {
  const response = await axiosInstance.get(`${reportBase(config)}/volunteers`, {
    ...config,
    params: cleanParams(params)
  });
  return response.data;
}

export async function getTrendReport(params = {}, config = {}) {
  const response = await axiosInstance.get(`${reportBase(config)}/trends`, {
    ...config,
    params: cleanParams(params)
  });
  return response.data;
}

export async function getImpactReport(params = {}, config = {}) {
  const response = await axiosInstance.get(`${reportBase(config)}/impact`, {
    ...config,
    params: cleanParams(params)
  });
  return response.data;
}

export async function getOwnPartnerContributionReport(params = {}, config = {}) {
  const response = await axiosInstance.get('/api/partner/reports/contributions', {
    ...config,
    params: cleanParams(params)
  });
  return response.data;
}

export async function getOwnPartnerResourceReport(params = {}, config = {}) {
  const response = await axiosInstance.get('/api/partner/reports/resources', {
    ...config,
    params: cleanParams(params)
  });
  return response.data;
}

export async function exportReportCSV(reportType, params = {}, config = {}) {
  const endpoint =
    reportType === 'partner-contributions'
      ? '/api/partner/reports/contributions/export'
      : reportType === 'partner-resources'
        ? '/api/partner/reports/resources/export'
        : `${reportBase(config)}/${reportType}/export`;

  const response = await axiosInstance.get(endpoint, {
    params: cleanParams(params),
    responseType: 'blob'
  });

  const filename = parseFilename(response.headers?.['content-disposition'], reportType);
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
